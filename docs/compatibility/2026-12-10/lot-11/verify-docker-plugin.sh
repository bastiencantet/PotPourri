#!/usr/bin/env bash
set -euo pipefail

exec > >(tee -a /var/log/jzedi-docker-smoke.log /dev/ttyAMA0) 2>&1
operation=
compose=false
compose_cli=false
devcontainer=false
case "${1:-}" in
    --compose-tree) compose=true ;;
    --compose-cli) compose=true; compose_cli=true ;;
    --devcontainer-inspect) devcontainer=true ;;
    --allow-fixture-stop) operation=stop ;;
    --allow-fixture-start) operation=start ;;
    --allow-fixture-delete) operation=delete ;;
    "") ;;
    *) echo "Expected --compose-tree, --compose-cli, --devcontainer-inspect, --allow-fixture-start, --allow-fixture-stop, --allow-fixture-delete or no arguments" >&2; exit 2 ;;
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
    container_name: fixture-app
    network_mode: none
    pull_policy: never
    environment:
      FIXTURE_DETAIL: fixture-detail-value
    command: ["/bin/sh", "-c", "printf '%s\\n' fixture-log-line; sleep 180"]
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
if $devcontainer; then
    devcontainer_dir="$runtime/devcontainer"
    mkdir -p "$devcontainer_dir"
    printf '%s\n' '{"image":"rancher/mirrored-library-busybox:1.37.0"}' > "$devcontainer_dir/.devcontainer.json"
    labels+=(
        --label com.intellij.devcontainer.id=fixture-devcontainer
        --label com.intellij.devcontainer.presentable.name=fixture-app
        --label com.intellij.devcontainer.json.path=/fixture-dev/.devcontainer.json
        --env DEVCONTAINER_CONFIG_PATH=/fixture-dev/.devcontainer.json
        --mount "type=bind,source=$devcontainer_dir,target=/fixture-dev,readonly"
    )
fi
if $compose_cli; then
    echo 'a1f85584584d0c3c489f31f015c97eb543f1f0949fdc5ce3ded88c05a5188729  docker-compose' \
        | (cd "$seed" && sha256sum -c -)
    compose_binary=/usr/local/lib/jzedi-docker/compose-cli
    install -m 755 "$seed/docker-compose" "$compose_binary"
    export DOCKER_HOST="$socket" DOCKER_CONFIG="$runtime/client"
    compose_fixture() {
        "$compose_binary" --project-name fixture-stack --project-directory "$compose_dir" \
            -f "$compose_dir/compose.yaml" "$@"
    }
    compose_fixture version --short | grep -Eq '^v?2\.31\.0$'
    sed -i 's/fixture-detail-value/fixture-detail-before/' "$compose_dir/compose.yaml"
    compose_fixture up -d --pull never --no-build
    first_id=$(compose_fixture ps -aq fixture-web)
    [[ "$first_id" =~ ^[0-9a-f]{64}$ ]]
    sed -i 's/fixture-detail-before/fixture-detail-value/' "$compose_dir/compose.yaml"
    compose_fixture up -d --pull never --no-build
    second_id=$(compose_fixture ps -aq fixture-web)
    [[ "$second_id" =~ ^[0-9a-f]{64}$ && "$second_id" != "$first_id" ]]
    docker inspect --format '{{range .Config.Env}}{{println .}}{{end}}' "$container" | grep -qx FIXTURE_DETAIL=fixture-detail-value
    echo 'JZEDI DOCKER COMPOSE_RECREATED'
    logfile=$(docker inspect --format '{{.LogPath}}' "$container")
    for attempt in $(seq 1 5); do
        if [[ -s "$logfile" ]]; then break; fi
        sleep 1
    done
else
    docker run -d --name "$container" --network none --pull=never --env FIXTURE_DETAIL=fixture-detail-value "${labels[@]}" \
    rancher/mirrored-library-busybox:1.37.0 /bin/sh -c 'printf "%s\n" fixture-log-line; sleep 180'
fi
[[ $(docker inspect --format '{{.State.Running}}' "$container") == true ]]
docker logs "$container" | grep -qx fixture-log-line
if $devcontainer; then
    docker exec "$container" /bin/cat /fixture-dev/.devcontainer.json         | grep -Fxq '{"image":"rancher/mirrored-library-busybox:1.37.0"}'
    echo 'JZEDI DOCKER DEVCONTAINER_RUNNING_VERIFIED'
fi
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
    if $compose_cli; then
        compose_fixture stop -t 2
        [[ $(docker inspect --format '{{.State.Running}}' "$container") == false ]]
        compose_fixture down -t 2
        echo 'JZEDI DOCKER COMPOSE_STOP_DOWN_VERIFIED'
    else
        docker stop --time 2 "$container"
    fi
fi
if [[ "$operation" != delete ]] && ! $compose_cli; then docker rm "$container"; fi
[[ -z $(docker ps --all --filter "name=^/${container}$" --format '{{.Names}}') ]]
echo 'JZEDI DOCKER LIVE_REPLAY_CONTAINER_REMOVED'
