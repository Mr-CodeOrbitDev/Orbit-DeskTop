#!/bin/bash
rm -rf /tmp/.X1-lock /tmp/.X11-unix
Xtigervnc :1 -geometry "${GEOMETRY:-720x1600}" -depth 24 -localhost -SecurityTypes None -rfbport 5901 &
sleep 2
export DISPLAY=:1
export MOZ_DISABLE_CONTENT_SANDBOX=1
dbus-launch --exit-with-session startxfce4 &
exec websockify --web=/usr/share/novnc 127.0.0.1:6080 localhost:5901
