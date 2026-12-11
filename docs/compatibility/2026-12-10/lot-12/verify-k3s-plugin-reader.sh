#!/usr/bin/env bash
set -euo pipefail

exec > >(tee -a /var/log/jzedi-kube-smoke.log /dev/ttyAMA0) 2>&1
publish_events=false
delete_proof=''
apply_proof=''
allow_fixture_creation=false
allow_fixture_deletion=false
if [[ "${1:-}" == "--publish-events" && $# == 1 ]]; then
    publish_events=true
elif [[ "${1:-}" == "--delete-pod" && $# == 2 && "${2:-}" =~ ^[0-9a-f]{32}$ ]]; then
    delete_proof=$2
elif [[ "${1:-}" == "--apply-configmap" && $# == 2 && "${2:-}" =~ ^[0-9a-f]{32}$ ]]; then
    apply_proof=$2
elif [[ "${1:-}" == "--create-configmap" && $# == 2 && "${2:-}" =~ ^[0-9a-f]{32}$ ]]; then
    apply_proof=$2
    allow_fixture_creation=true
elif [[ "${1:-}" == "--configmap-lifecycle" && $# == 2 && "${2:-}" =~ ^[0-9a-f]{32}$ ]]; then
    apply_proof=$2
    allow_fixture_creation=true
    allow_fixture_deletion=true
elif [[ $# != 0 ]]; then
    echo "Expected --publish-events, --delete-pod, --apply-configmap, --create-configmap or --configmap-lifecycle with the fixture proof, or no arguments" >&2
    exit 2
fi
seed=/mnt/jzedi-seed
install -m 755 "$seed/k3s-arm64" /usr/local/bin/k3s
mkdir -p /var/lib/rancher/k3s/agent/images
cp "$seed/images.zst" /var/lib/rancher/k3s/agent/images/k3s-airgap-images-arm64.tar.zst
node=$(ip -4 route get 10.0.2.2 | sed -n 's/.* src \([0-9.]*\).*/\1/p' | head -1)
test -n "$node"
systemd-run --unit=jzedi-throwaway-k3s /usr/local/bin/k3s server --node-ip "$node" \
    --disable traefik --disable metrics-server --disable servicelb --disable coredns --disable local-storage \
    --flannel-backend=none --disable-network-policy --write-kubeconfig-mode 0600
trap 'systemctl stop jzedi-throwaway-k3s 2>/dev/null || true' EXIT
export KUBECONFIG=/etc/rancher/k3s/k3s.yaml
kube() { /usr/local/bin/k3s kubectl --kubeconfig "$KUBECONFIG" "$@"; }
for attempt in $(seq 1 50); do
    if kube get --raw=/readyz 2>/dev/null | grep -qx ok; then break; fi
    if ! systemctl is-active --quiet jzedi-throwaway-k3s || [[ "$attempt" == 50 ]]; then
        journalctl -u jzedi-throwaway-k3s -n 30 --no-pager
        exit 1
    fi
    sleep 2
done
kube get --raw=/readyz | grep -qx ok
echo 'JZEDI K3S API_READY'
node_name=''
for attempt in $(seq 1 30); do
    node_name=$(kube get nodes -o name)
    [[ -n "$node_name" ]] && break
    sleep 2
done
[[ "$node_name" == node/jzedi-k3s-fixture ]]
kube get "$node_name" >/dev/null
for attempt in $(seq 1 30); do
    if /usr/local/bin/k3s crictl images -o json 2>/dev/null | grep -q 'rancher/mirrored-pause:3.6'; then break; fi
    if [[ "$attempt" == 30 ]]; then
        journalctl -u jzedi-throwaway-k3s --no-pager | grep -Ei 'images|import' | tail -25
        exit 1
    fi
    sleep 2
done
echo 'JZEDI K3S OFFLINE_SANDBOX_IMAGE_IMPORTED'

namespace=fixture-space
kube create namespace "$namespace"
if [[ -n "$delete_proof" ]]; then
    kube annotate namespace "$namespace" "potpourri.local/delete-proof=$delete_proof"
fi
if [[ -n "$apply_proof" ]]; then
    kube annotate namespace "$namespace" "potpourri.local/apply-proof=$apply_proof"
    if $allow_fixture_deletion; then
        kube annotate namespace "$namespace" 'potpourri.local/configmap-lifecycle=true'
    fi
    if ! $allow_fixture_creation; then
        kube -n "$namespace" create configmap fixture-config --from-literal=value=fixture-initial
    fi
fi
kube -n "$namespace" create serviceaccount services-fixture
kube -n "$namespace" create serviceaccount fixture-reader
resources=namespaces,pods,pods/log
if $publish_events; then resources+=,events; fi
kube create clusterrole fixture-reader --verb=get,list,watch --resource="$resources"
kube create clusterrolebinding fixture-reader --clusterrole=fixture-reader --serviceaccount="$namespace:fixture-reader"
kube -n "$namespace" run fixture-worker --restart=Never --image-pull-policy=Never \
    --image=docker.io/rancher/mirrored-library-busybox:1.37.0 \
    --overrides='{"spec":{"serviceAccountName":"services-fixture","automountServiceAccountToken":false,"hostNetwork":true,"nodeName":"jzedi-k3s-fixture","terminationGracePeriodSeconds":1}}' \
    --command -- /bin/sh -c 'printf "%s\n" fixture-pod-log-line; sleep 180'
kube -n "$namespace" wait --for=condition=Ready pod/fixture-worker --timeout=60s
kube -n "$namespace" logs fixture-worker | grep -qx fixture-pod-log-line

reader=$(mktemp /run/jzedi-reader.XXXXXX)
token=$(kube -n "$namespace" create token fixture-reader --duration=10m)
read_kube() { /usr/local/bin/k3s kubectl --kubeconfig "$reader" "$@"; }
read_kube config set-cluster test-only --server=https://127.0.0.1:6443 --insecure-skip-tls-verify=true
read_kube config set-credentials fixture-reader --token="$token"
unset token
read_kube config set-context test-only --cluster=test-only --user=fixture-reader
read_kube config use-context test-only
read_kube auth can-i get pods --subresource=log --namespace "$namespace" --quiet
if read_kube auth can-i delete pods --namespace "$namespace" --quiet; then
    echo 'Fixture reader unexpectedly has permission to delete pods'
    exit 1
fi
if [[ -n "$delete_proof" ]]; then
    kube -n "$namespace" create role fixture-pod-delete --verb=delete --resource=pods --resource-name=fixture-worker
    kube -n "$namespace" create rolebinding fixture-pod-delete --role=fixture-pod-delete \
        --serviceaccount="$namespace:fixture-reader"
    read_kube auth can-i delete pod/fixture-worker --namespace "$namespace" --quiet
    if read_kube auth can-i delete pod/other-pod --namespace "$namespace" --quiet ||
       read_kube auth can-i delete pod/fixture-worker --namespace default --quiet ||
       read_kube auth can-i create pods --namespace "$namespace" --quiet; then
        echo 'Fixture account unexpectedly has permissions beyond its one pod'
        exit 1
    fi
fi
if [[ -n "$apply_proof" ]]; then
    kube -n "$namespace" create role fixture-configmap-patch --verb=get,patch         --resource=configmaps --resource-name=fixture-config
    kube -n "$namespace" create rolebinding fixture-configmap-patch --role=fixture-configmap-patch         --serviceaccount="$namespace:fixture-reader"
    read_kube auth can-i patch configmap/fixture-config --namespace "$namespace" --quiet
    if read_kube auth can-i patch configmap/other-config --namespace "$namespace" --quiet ||
       read_kube auth can-i patch configmap/fixture-config --namespace default --quiet; then
        echo 'Fixture account unexpectedly has permissions beyond its one ConfigMap'
        exit 1
    fi
    if $allow_fixture_deletion; then
        kube -n "$namespace" create role fixture-configmap-delete --verb=delete --resource=configmaps --resource-name=fixture-config
        kube -n "$namespace" create rolebinding fixture-configmap-delete --role=fixture-configmap-delete \
            --serviceaccount="$namespace:fixture-reader"
        kube -n "$namespace" create role fixture-configmap-list --verb=list,watch --resource=configmaps
        kube -n "$namespace" create rolebinding fixture-configmap-list --role=fixture-configmap-list \
            --serviceaccount="$namespace:fixture-reader"
        read_kube auth can-i delete configmap/fixture-config --namespace "$namespace" --quiet
        if read_kube auth can-i delete configmap/other-config --namespace "$namespace" --quiet ||
           read_kube auth can-i delete configmap/fixture-config --namespace default --quiet ||
           read_kube auth can-i deletecollection configmaps --namespace "$namespace" --quiet; then
            echo 'Fixture account unexpectedly can delete other resources'
            exit 1
        fi
        echo 'JZEDI K3S ONE_CONFIGMAP_DELETE_ONLY'
    elif read_kube auth can-i delete configmap/fixture-config --namespace "$namespace" --quiet; then
        echo 'Fixture account unexpectedly can delete the ConfigMap'
        exit 1
    fi
    if $allow_fixture_creation; then
        kube apply -f - <<'YAML'
apiVersion: admissionregistration.k8s.io/v1
kind: ValidatingAdmissionPolicy
metadata:
  name: jzedi-one-fixture-configmap
spec:
  failurePolicy: Fail
  matchConstraints:
    resourceRules:
      - apiGroups: [""]
        apiVersions: ["v1"]
        operations: ["CREATE"]
        resources: ["configmaps"]
        scope: Namespaced
  matchConditions:
    - name: fixture-account
      expression: "request.userInfo.username == 'system:serviceaccount:fixture-space:fixture-reader'"
  validations:
    - expression: "request.namespace == 'fixture-space' && object.metadata.name == 'fixture-config'"
      message: Only the named disposable ConfigMap may be created
      reason: Forbidden
---
apiVersion: admissionregistration.k8s.io/v1
kind: ValidatingAdmissionPolicyBinding
metadata:
  name: jzedi-one-fixture-configmap
spec:
  policyName: jzedi-one-fixture-configmap
  validationActions: [Deny]
YAML
        kube -n "$namespace" create role fixture-configmap-create --verb=create --resource=configmaps
        kube -n "$namespace" create rolebinding fixture-configmap-create --role=fixture-configmap-create \
            --serviceaccount="$namespace:fixture-reader"
        read_kube auth can-i create configmaps --namespace "$namespace" --quiet
        if read_kube auth can-i create configmaps --namespace default --quiet; then
            echo 'Fixture account unexpectedly has create permission outside the namespace'
            exit 1
        fi
        for attempt in $(seq 1 15); do
            denial=$(read_kube -n "$namespace" create configmap other-config --dry-run=server \
                --from-literal=value=denied 2>&1 || true)
            if [[ "$denial" == *'Only the named disposable ConfigMap may be created'* ]]; then break; fi
            if [[ "$attempt" == 15 ]]; then
                echo 'The admission policy did not reject the dry run for the wrong ConfigMap'
                exit 1
            fi
            sleep 1
        done
        read_kube -n "$namespace" create configmap fixture-config --dry-run=server --from-literal=value=probe
        [[ -z $(kube -n "$namespace" get configmap fixture-config --ignore-not-found -o name) ]]
        echo 'JZEDI K3S ONE_CONFIGMAP_CREATE_ONLY'
    else
        if read_kube auth can-i create configmaps --namespace "$namespace" --quiet; then
            echo 'Fixture account unexpectedly has create permission'
            exit 1
        fi
        echo 'JZEDI K3S ONE_CONFIGMAP_PATCH_ONLY'
    fi
fi
echo 'JZEDI K3S READ_AND_DENIAL_VERIFIED'
read_kube proxy --address=0.0.0.0 --port=18081 --accept-hosts='^127[.]0[.]0[.]1(:[0-9]+)?$' &
proxy=$!
trap 'kill "$proxy" 2>/dev/null || true; rm -f "$reader"; systemctl stop jzedi-throwaway-k3s || true' EXIT
for attempt in $(seq 1 30); do
    if curl --noproxy '*' -fsS "http://127.0.0.1:18081/api/v1/namespaces/$namespace/pods/fixture-worker/log" | grep -qx fixture-pod-log-line; then break; fi
    if [[ "$attempt" == 30 ]]; then exit 1; fi
    sleep 1
done
event() {
    local name=$1 message=$2 now uid
    now=$(date -u '+%Y-%m-%dT%H:%M:%SZ')
    uid=$(kube -n "$namespace" get pod fixture-worker -o jsonpath='{.metadata.uid}')
    kube create -f - <<EOF
apiVersion: v1
kind: Event
metadata:
  name: $name
  namespace: $namespace
involvedObject:
  apiVersion: v1
  kind: Pod
  name: fixture-worker
  namespace: $namespace
  uid: $uid
reason: FixturePodScheduled
message: $message
source:
  component: fixture-scheduler
firstTimestamp: "$now"
lastTimestamp: "$now"
count: 1
type: Normal
EOF
}
if $publish_events; then
    event fixture-event "fixture event returned by the namespaced API"
    read_kube -n "$namespace" get events fixture-event -o jsonpath='{.message}' | grep -Fxq 'fixture event returned by the namespaced API'
fi
if [[ -n "$delete_proof" ]]; then
    kube -n "$namespace" get pod fixture-worker -o jsonpath='Guest pod phase before replay: {.status.phase}{"\n"}'
    echo 'JZEDI K3S SINGLE_POD_LOOPBACK_READY'
    pod=''
    for attempt in $(seq 1 75); do
        pod=$(kube -n "$namespace" get pod fixture-worker --ignore-not-found -o name)
        [[ -z "$pod" ]] && break
        sleep 1
    done
    if [[ -n "$pod" ]]; then
        kube delete namespace "$namespace" --wait=true --timeout=60s
        echo 'Fixture pod was still present before cleanup' >&2
        exit 1
    fi
    echo 'JZEDI K3S SINGLE_POD_DELETE_VERIFIED'
    sleep 12
else
    echo 'JZEDI K3S READ_ONLY_LOOPBACK_READY'
    if [[ -n "$apply_proof" ]]; then
        for attempt in $(seq 1 95); do
            value=$(kube -n "$namespace" get configmap fixture-config --ignore-not-found -o jsonpath='{.data.value}')
            if [[ "$value" == fixture-revised ]]; then break; fi
            if [[ "$attempt" == 95 ]]; then
                kube delete namespace "$namespace" --wait=true --timeout=60s
                echo 'The expected ConfigMap revision never reached the disposable guest'
                exit 1
            fi
            sleep 1
        done
        echo 'JZEDI K3S CONFIGMAP_REVISED'
        if $allow_fixture_deletion; then
            kube annotate namespace "$namespace" 'potpourri.local/configmap-revised=true'
            for attempt in $(seq 1 50); do
                if [[ -z $(kube -n "$namespace" get configmap fixture-config --ignore-not-found -o name) ]]; then break; fi
                if [[ "$attempt" == 50 ]]; then
                    echo 'The expected ConfigMap deletion never reached the disposable guest'
                    exit 1
                fi
                sleep 1
            done
            echo 'JZEDI K3S CONFIGMAP_DELETED'
        fi
        sleep 12
    elif $publish_events; then
        sleep 22
        event fixture-event-later "a later fixture event without manual refresh"
        read_kube -n "$namespace" get events fixture-event-later -o jsonpath='{.message}' | grep -Fxq 'a later fixture event without manual refresh'
        echo 'JZEDI K3S LATER_EVENT_PUBLISHED'
        sleep 55
    else
        sleep 100
    fi
    kube -n "$namespace" delete pod fixture-worker --grace-period=2 --wait=true
fi
kube delete namespace "$namespace" --wait=true --timeout=60s
if $allow_fixture_creation; then
    kube delete validatingadmissionpolicybinding jzedi-one-fixture-configmap
    kube delete validatingadmissionpolicy jzedi-one-fixture-configmap
fi
echo 'JZEDI K3S LIVE_REPLAY_NAMESPACE_REMOVED'
