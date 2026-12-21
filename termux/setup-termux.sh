#!/data/data/com.termux/files/usr/bin/bash
# Desktop 11 - one-time Termux setup (run this once inside Termux)
set -e

echo "==> Allowing the Desktop 11 app to control Termux"
mkdir -p ~/.termux
touch ~/.termux/termux.properties
sed -i '/^allow-external-apps/d' ~/.termux/termux.properties
echo "allow-external-apps = true" >> ~/.termux/termux.properties

echo "==> Installing proot-distro and Debian"
pkg update -y
pkg install -y proot-distro
ROOTFS="$PREFIX/var/lib/proot-distro/installed-rootfs/debian"
[ -d "$ROOTFS" ] || proot-distro install debian

echo "==> Installing the desktop (XFCE + VNC + noVNC) inside Debian"
cat > "$ROOTFS/root/desktop-setup.sh" <<'INNER'
#!/bin/bash
export DEBIAN_FRONTEND=noninteractive
apt-get update
apt-get install -y xfce4 xfce4-terminal dbus-x11 tigervnc-standalone-server novnc websockify
mkdir -p /root/.vnc
cat > /root/.vnc/xstartup <<'XS'
#!/bin/sh
unset SESSION_MANAGER
unset DBUS_SESSION_BUS_ADDRESS
exec startxfce4
XS
chmod +x /root/.vnc/xstartup
INNER
chmod +x "$ROOTFS/root/desktop-setup.sh"
proot-distro login debian -- bash /root/desktop-setup.sh

echo "==> Creating start / stop scripts used by the app"
cat > ~/desktop11-start.sh <<'EOF'
#!/data/data/com.termux/files/usr/bin/bash
pkill -f websockify 2>/dev/null
pkill -f proot 2>/dev/null
sleep 1
termux-wake-lock 2>/dev/null
exec proot-distro login debian -- bash -c 'rm -rf /tmp/.X1-lock /tmp/.X11-unix/X1; vncserver -kill :1 >/dev/null 2>&1; vncserver :1 -geometry 1280x720 -localhost yes -SecurityTypes None --I-KNOW-THIS-IS-INSECURE && exec websockify --web=/usr/share/novnc 6080 localhost:5901'
EOF

cat > ~/desktop11-stop.sh <<'EOF'
#!/data/data/com.termux/files/usr/bin/bash
pkill -f websockify 2>/dev/null
pkill -f proot 2>/dev/null
termux-wake-unlock 2>/dev/null
exit 0
EOF

chmod +x ~/desktop11-start.sh ~/desktop11-stop.sh

echo ""
echo "DONE. Now fully close Termux (Exit from its notification), open it again,"
echo "then open the Desktop 11 app and press 'Turn ON Desktop'."
