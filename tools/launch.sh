#!/bin/bash
# launch the "Ocean Winter Test" instance and wait for the main menu / crash
export DISPLAY=:1 WAYLAND_DISPLAY=wayland-0 XAUTHORITY=$(ls /run/user/1000/xauth_* | head -1)
D="$HOME/.local/share/PrismLauncher/instances/Ocean Winter Test/minecraft"
rm -f "$D/logs/latest.log"
(nohup prismlauncher -d $HOME/.cache/prism-oceanwinter -l "Ocean Winter Test" >/dev/null 2>&1 &)
for i in $(seq 1 60); do P=$(ps -eo pid,args | awk '/[c]laudecraft.port=25644/ && $2 ~ /java/ {print $1}' | head -1); [ -n "$P" ] && break; sleep 2; done
echo "pid=$P"
for i in $(seq 1 200); do
  grep -qE 'Startup took|Sound engine started' "$D/logs/latest.log" 2>/dev/null && { echo READY; break; }
  kill -0 "$P" 2>/dev/null || { echo DIED; ls -t "$D/crash-reports" 2>/dev/null | head -1; break; }
  sleep 2
done
