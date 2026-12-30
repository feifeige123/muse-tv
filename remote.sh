#!/bin/bash
# Muse TV 远程通道 (不在同局域网)
# 用法:
#  A) 经客户家路由器(Tailscale): remote.sh router <路由器TailscaleIP> <电视局域网IP> <配对码文件> <接口> [curl参数...]
#     例: remote.sh router <路由器TailscaleIP> <电视局域网IP> code.txt /ping
#  B) 电视装了Tailscale App直连: remote.sh direct <电视TailscaleIP> <配对码文件> <接口> [curl参数...]
set -e
MODE=$1; shift
if [ "$MODE" = "router" ]; then
  ROUTER=$1; TV=$2; CODEFILE=$3; ROUTE=$4; shift 4
  CODE=$(cat "$CODEFILE")
  LP=$((20000 + RANDOM % 20000))
  ssh -i ~/.ssh/id_rsa_router -o IdentitiesOnly=yes -o BatchMode=yes \
    -o StrictHostKeyChecking=accept-new -o ConnectTimeout=15 -o ExitOnForwardFailure=yes \
    -o ProxyCommand="python3 $HOME/workspace/router-access/proxy-connect.py %h %p" \
    -N -L $LP:$TV:18099 root@$ROUTER &
  TUN=$!
  trap "kill $TUN 2>/dev/null" EXIT
  for i in $(seq 1 30); do curl -s -m 2 -H "X-Pair-Code: $CODE" http://127.0.0.1:$LP/ping >/dev/null 2>&1 && break; sleep 0.5; done
  curl -s -m 30 -H "X-Pair-Code: $CODE" "http://127.0.0.1:$LP$ROUTE" "$@"
  echo
elif [ "$MODE" = "direct" ]; then
  TV=$1; CODEFILE=$2; ROUTE=$3; shift 3
  CODE=$(cat "$CODEFILE")
  # 经 Tailscale 代理直连电视 100.x:18099
  python3 - "$TV" "$CODE" "$ROUTE" <<'PY'
import socket,sys,subprocess,os
tv,code,route=sys.argv[1],sys.argv[2],sys.argv[3]
# 复用 proxy-connect.py 建立到 tailscale 的连接: 它把 stdin/stdout 接到目标
p=subprocess.Popen(["python3",os.path.expanduser("~/workspace/router-access/proxy-connect.py"),tv,"18099"],
                   stdin=subprocess.PIPE,stdout=subprocess.PIPE)
req=f"GET {route} HTTP/1.0\r\nX-Pair-Code: {code}\r\n\r\n".encode()
out,_=p.communicate(req,timeout=30)
sys.stdout.write(out.decode(errors="replace").split("\r\n\r\n",1)[-1])
PY
else
  echo "usage: remote.sh router|direct ..." >&2; exit 1
fi
