FROM debian:trixie-slim
RUN apt-get update && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
    xfce4 xfce4-terminal mousepad dbus-x11 tigervnc-standalone-server novnc websockify \
    fonts-dejavu-core adwaita-icon-theme ca-certificates evince ristretto xarchiver fonts-noto-core xfce4-taskmanager xfce4-screenshooter firefox-esr synaptic thunar && apt-get clean && rm -rf /var/lib/apt/lists/*
# compositing off = much faster software rendering
RUN mkdir -p /root/.config/xfce4/xfconf/xfce-perchannel-xml && printf '%s\n' \
    '<?xml version="1.0" encoding="UTF-8"?>' '<channel name="xfwm4" version="1.0">' \
    '<property name="general" type="empty"><property name="use_compositing" type="bool" value="false"/></property>' \
    '</channel>' > /root/.config/xfce4/xfconf/xfce-perchannel-xml/xfwm4.xml
RUN echo 'APT::Sandbox::User "root";' > /etc/apt/apt.conf.d/99proot
COPY start.sh /root/start.sh
