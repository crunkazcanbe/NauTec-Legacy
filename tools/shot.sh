#!/bin/bash
# shot.sh NAME  -> ~/Pictures/NauTecAuroral/nautec_NAME.png (+ scratch preview)
export CCRAFT_PORT=25644
sleep ${WAIT:-1}; ~/bin/ccraft shot >/dev/null
D="$HOME/.local/share/PrismLauncher/instances/Ocean Winter Test/minecraft/screenshots"
mkdir -p ~/Pictures/NauTecAuroral
python3 -c "
from PIL import Image; im=Image.open('$D/claudecraft.png'); im.save('$HOME/Pictures/NauTecAuroral/nautec_$1.png'); im.thumbnail((1200,700)); im.save('/tmp/claude-1000/-home-user/8683e465-6968-47d3-8b07-1bdd3b1b046c/scratchpad/s.png')"
