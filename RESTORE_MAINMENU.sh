#!/bin/bash
set -e
git show b482655dc9891bb895464def28dcae04254b2c12:src/game/java/net/minecraft/client/gui/GuiMainMenu.java \
  > src/game/java/net/minecraft/client/gui/GuiMainMenu.java
sed -i 's/Eaglercraft 1.12.2 (/Shadow Client (/g' src/game/java/net/minecraft/client/gui/GuiMainMenu.java
echo "GuiMainMenu restored and rebranded to Shadow Client"
