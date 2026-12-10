#!/usr/bin/env bash
set -euo pipefail

exec > >(tee -a /var/log/jzedi-docker-smoke.log /dev/ttyAMA0) 2>&1
operation=
compose=false
case "${1:-}" in
    --compose-tree) compose=true ;;
    --allow-fixture-stop) operation=stop ;;
    --allow-fixture-start) operation=start ;;
    --allow-fixture-delete) operation=delete ;;
    "") ;;
    *) echo "Expected --compose-tree, --allow-fixture-start, --allow-fixture-stop, --allow-fixture-delete or no arguments" >&2; exit 2 ;;
esac
seed=/mnt/jzedi-seed
runtime=/run/jzedi-docker
mkdir -p "$runtime" /var/lib/jzedi-docker /usr/local/lib/jzedi-docker "$runtime/client"
tar -xzf "$seed/docker.tgz" -C /usr/local/lib/jzedi-docker
export PATH="/usr/local/lib/jzedi-docker/docker:/usr/sbin:/usr/bin:/sbin:/bin"
printf '{}\n' > "$runtime/daemon.json"
socket=unix://$runtime/docker.sock
docker() { command docker --config "$runtime/client" --host "$socket" "$@"; }
dockerd --host "$socket" --data-root /var/lib/jzedi-docker --exec-root "$runtime/exec" \
    --pidfile "$runtime/pid" --config-file "$runtime/daemon.json" --bridge none \
    --iptables=false --ip6tables=false --ip-masq=false --ip-forward=false --storage-driver=vfs \
    >/var/log/jzedi-dockerd.log 2>&1 &
server=$!
trap 'kill "${server}" 2>/dev/null || true' EXIT
for attempt in $(seq 1 40); do
    if docker version --format '{{.Server.Version}}' 2>/dev/null | grep -qx '27.5.1'; then break; fi
    if ! kill -0 "$server" || [[ "$attempt" == 40 ]]; then
        tail -30 /var/log/jzedi-dockerd.log
        exit 1
    fi
    sleep 1
done
docker version --format '{{.Server.Version}}' | grep -qx '27.5.1'
echo 'JZEDI DOCKER ENGINE_READY'

docker load -i "$seed/fixture.tar"
container=fixture-app
labels=()
if $compose; then
    compose_dir="$runtime/compose"
    mkdir -p "$compose_dir"
    cat > "$compose_dir/compose.yaml" <<'YAML'
services:
  fixture-web:
    image: rancher/mirrored-library-busybox:1.37.0
YAML
    labels=(
        --label com.docker.compose.project=fixture-stack
        --label com.docker.compose.service=fixture-web
        --label com.docker.compose.container-number=1
        --label com.docker.compose.version=2.31.0
        --label "com.docker.compose.project.working_dir=$compose_dir"
        --label "com.docker.compose.project.config_files=$compose_dir/compose.yaml"
    )
fi
docker run -d --name "$container" --network none --pull=never --env FIXTURE_DETAIL=fixture-detail-value "${labels[@]}" \
    rancher/mirrored-library-busybox:1.37.0 /bin/sh -c 'printf "%s\n" fixture-log-line; sleep 180'
[[ $(docker inspect --format '{{.State.Running}}' "$container") == true ]]
docker logs "$container" | grep -qx fixture-log-line
proxy_args=("$runtime/docker.sock")
if [[ -n "$operation" ]]; then
    identity=$(docker inspect --format '{{.Id}}' "$container")
    [[ "$identity" =~ ^[0-9a-f]{64}$ ]]
    proxy_args+=("$identity" "$operation")
    if [[ "$operation" != stop ]]; then
        docker stop --time 2 "$container"
        [[ $(docker inspect --format '{{.State.Running}}' "$container") == false ]]
    fi
fi
python3 "$seed/dockerapi.py" "${proxy_args[@]}" &
proxy=$!
trap 'kill "$proxy" 2>/dev/null || true; kill "$server" 2>/dev/null || true' EXIT
for attempt in $(seq 1 15); do
    if curl --noproxy '*' -fsS http://127.0.0.1:18081/_ping | grep -qx OK; then break; fi
    if [[ "$attempt" == 15 ]]; then exit 1; fi
    sleep 1
done
[[ $(curl --noproxy '*' -s -o /dev/null -w '%{http_code}' -X POST http://127.0.0.1:18081/containers/fixture-app/stop) == 403 ]]
if [[ -n "$operation" ]]; then
    echo "JZEDI DOCKER ${operation^^}_LOOPBACK_READY"
    expected=false
    if [[ "$operation" == start ]]; then expected=true; fi
    for attempt in $(seq 1 80); do
        if [[ "$operation" == delete ]]; then
            if [[ -z $(docker ps --all --filter "name=^/${container}$" --format '{{.Names}}') ]]; then break; fi
        elif [[ $(docker inspect --format '{{.State.Running}}' "$container") == "$expected" ]]; then break
        fi
        if [[ "$attempt" == 80 ]]; then
            echo "JZEDI DOCKER ${operation^^}_NOT_OBSERVED"
            exit 1
        fi
        sleep 1
    done
    echo "JZEDI DOCKER PLUGIN_${operation^^}_OBSERVED"
    sleep 12
    if [[ "$operation" == start ]]; then docker stop --time 2 "$container"; fi
else
    if $compose; then
        [[ $(docker inspect --format '{{index .Config.Labels "com.docker.compose.project"}}' "$container") == fixture-stack ]]
        echo 'JZEDI DOCKER COMPOSE_LABELS_VERIFIED'
    fi
    echo 'JZEDI DOCKER READ_ONLY_LOOPBACK_READY'
    sleep 100
    docker stop --time 2 "$container"
fi
if [[ "$operation" != delete ]]; then docker rm "$container"; fi
[[ -z $(docker ps --all --filter "name=^/${container}$" --format '{{.Names}}') ]]
echo 'JZEDI DOCKER LIVE_REPLAY_CONTAINER_REMOVED'
