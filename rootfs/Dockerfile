FROM debian:trixie-slim
RUN apt-get update && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
    xfce4 xfce4-terminal mousepad dbus-x11 tigervnc-standalone-server novnc websockify \
    fonts-dejavu-core adwaita-icon-theme ca-certificates xfce4-whiskermenu-plugin greybird-gtk-theme librsvg2-common evince ristretto xarchiver fonts-noto-core xfce4-taskmanager xfce4-screenshooter firefox-esr synaptic thunar && apt-get clean && rm -rf /var/lib/apt/lists/*
# compositing off = much faster software rendering
RUN mkdir -p /root/.config/xfce4/xfconf/xfce-perchannel-xml && printf '%s\n' \
    '<?xml version="1.0" encoding="UTF-8"?>' '<channel name="xfwm4" version="1.0">' \
    '<property name="general" type="empty"><property name="use_compositing" type="bool" value="false"/></property>' \
    '</channel>' > /root/.config/xfce4/xfconf/xfce-perchannel-xml/xfwm4.xml
RUN echo 'APT::Sandbox::User "root";' > /etc/apt/apt.conf.d/99proot
COPY start.sh /root/start.sh
COPY wallpaper.jpg /usr/share/backgrounds/orbit.jpg
COPY look/ /root/.config/
RUN for a in 3:thunar 4:firefox-esr 5:xfce4-terminal; do d=/root/.config/xfce4/panel/launcher-${a%:*}; mkdir -p $d; cp /usr/share/applications/${a#*:}.desktop $d/; done
COPY pad.html /usr/share/novnc/pad.html
RUN apt-get update && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
    synaptic gimp thunderbird geany galculator aisleriot gnome-mines && apt-get clean && rm -rf /var/lib/apt/lists/*
RUN echo 'APT::Sandbox::User "root";' > /etc/apt/apt.conf.d/99proot
COPY app-store.desktop /usr/share/applications/app-store.desktop
RUN mkdir -p /root/Desktop && cd /root/Desktop && for a in app-store firefox-esr thunar xfce4-terminal thunderbird gimp geany org.xfce.mousepad org.xfce.ristretto galculator sol org.gnome.Mines xfce-settings-manager; do \
    f=/usr/share/applications/$a.desktop; if [ -f $f ]; then cp $f . && chmod +x $a.desktop; fi; done
RUN apt-get update && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends pulseaudio pulseaudio-utils && apt-get clean && rm -rf /var/lib/apt/lists/*
RUN apt-get update && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends curl git gh nodejs npm && apt-get clean && rm -rf /var/lib/apt/lists/*
RUN npm install -g vercel && npm cache clean --force
COPY workapps.sh /tmp/workapps.sh
RUN bash /tmp/workapps.sh
