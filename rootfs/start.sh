#!/bin/bash
rm -rf /tmp/.X1-lock /tmp/.X11-unix /tmp/pulse.sock /root/.config/pulse
export MOZ_DISABLE_CONTENT_SANDBOX=1
cat > /tmp/sound.pa <<'P'
load-module module-null-sink sink_name=out
set-default-sink out
load-module module-native-protocol-unix socket=/tmp/pulse.sock auth-anonymous=1
load-module module-simple-protocol-tcp listen=127.0.0.1 port=4711 source=out.monitor record=true rate=44100 format=s16le channels=2
P
pulseaudio -n -F /tmp/sound.pa --exit-idle-time=-1 --disable-shm=true &
export PULSE_SERVER=unix:/tmp/pulse.sock
Xtigervnc :1 -geometry "${GEOMETRY:-1080x675}" -depth 24 -localhost -SecurityTypes None -rfbport 5901 &
sleep 2
export DISPLAY=:1
dbus-launch --exit-with-session startxfce4 &
exec websockify --web=/usr/share/novnc 127.0.0.1:6080 localhost:5901
