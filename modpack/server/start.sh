#!/usr/bin/env bash
# Memory for the server. 4G suits a few friends, use more for a big group.
MEMORY=4G

cd "$(dirname "$0")" || exit 1
if ! command -v java >/dev/null; then
  echo "Java was not found. Install Java 25, then run this again."
  exit 1
fi
if [ ! -f fabric-server-launch.jar ]; then
  echo "First start: downloading Minecraft 26.4 and Fabric..."
  java -jar fabric-installer.jar server -mcversion 26.4 -loader 0.20.1 -downloadMinecraft || exit 1
fi
java -Xmx$MEMORY -jar fabric-server-launch.jar nogui
if ! grep -qs "eula=true" eula.txt; then
  echo
  echo "Read https://aka.ms/MinecraftEULA. If you agree, change eula=false to eula=true in eula.txt and run this again."
fi
