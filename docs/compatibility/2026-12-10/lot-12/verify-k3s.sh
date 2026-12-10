#!/usr/bin/env bash
set -euo pipefail

exec > >(tee -a /var/log/jzedi-kube-smoke.log /dev/ttyAMA0) 2>&1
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
namespace=jzedi-throwaway
kube create namespace "$namespace"
kube -n "$namespace" create configmap services-proof --from-literal=state=created
[[ $(kube -n "$namespace" get configmap services-proof -o jsonpath='{.data.state}') == created ]]
kube -n "$namespace" patch configmap services-proof --type merge -p '{"data":{"state":"modified"}}'
[[ $(kube -n "$namespace" get configmap services-proof -o jsonpath='{.data.state}') == modified ]]
kube -n "$namespace" delete configmap services-proof --wait=true
[[ -z $(kube -n "$namespace" get configmap services-proof --ignore-not-found -o name) ]]
echo 'JZEDI K3S CONFIGMAP_CREATE_PATCH_DELETE_VERIFIED'
kube -n "$namespace" create serviceaccount services-fixture
kube -n "$namespace" run services-proof --restart=Never --image-pull-policy=Never \
    --image=docker.io/rancher/mirrored-library-busybox:1.37.0 \
    --overrides='{"spec":{"serviceAccountName":"services-fixture","automountServiceAccountToken":false,"hostNetwork":true,"nodeName":"jzedi-k3s-fixture"}}' \
    --command -- /bin/sh -c 'printf "%s\n" fixture-pod-vm-log; sleep 40'

if ! kube -n "$namespace" wait --for=condition=Ready pod/services-proof --timeout=55s; then
    kube -n "$namespace" describe pod services-proof || true
    /usr/local/bin/k3s crictl images || true
    journalctl -u jzedi-throwaway-k3s --no-pager | grep -Ei 'fatal|exit|failed|oom|killed|shutdown|signal|containerd' | tail -65 || true
    journalctl -k --no-pager | grep -Ei 'oom|out of memory|killed process' | tail -10 || true
    exit 1
fi
kube -n "$namespace" logs services-proof | grep -qx fixture-pod-vm-log
kube -n "$namespace" delete pod services-proof --grace-period=2 --wait=true
[[ -z $(kube -n "$namespace" get pod services-proof --ignore-not-found -o name) ]]
kube -n "$namespace" delete serviceaccount services-fixture
echo 'JZEDI K3S RESOURCE_AND_POD_LOG_VERIFIED'
if ! kube delete namespace "$namespace" --wait=true --timeout=90s; then
    kube get namespace "$namespace" -o jsonpath='{.status.conditions}'
    exit 1
fi
[[ -z $(kube get namespace "$namespace" --ignore-not-found -o name) ]]
echo 'JZEDI K3S CREATE_PATCH_DELETE_VERIFIED'
