#!/usr/bin/env bash
# Forwards the VPS query APIs to the ports used by grafana-remote.compose.yaml.
# Offset ports let the tunnel run next to the local stack (9090/3100/3200).
set -euo pipefail

if [[ $# -ne 1 ]]; then
  echo "usage: $0 <ssh-target>   (e.g. user@vps.example.org)" >&2
  exit 1
fi

exec ssh -N \
  -o ExitOnForwardFailure=yes \
  -o ServerAliveInterval=30 \
  -L 127.0.0.1:19090:127.0.0.1:9090 \
  -L 127.0.0.1:13100:127.0.0.1:3100 \
  -L 127.0.0.1:13200:127.0.0.1:3200 \
  "$1"
