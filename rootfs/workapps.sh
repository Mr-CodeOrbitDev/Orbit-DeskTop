#!/bin/bash
set -e
A=/usr/share/applications
mk() { # file, name, command, icon, terminal
  printf '[Desktop Entry]\nType=Application\nName=%s\nExec=%s\nIcon=%s\nTerminal=%s\nCategories=Network;\n' "$2" "$3" "$4" "${5:-false}" > $A/$1.desktop
  mkdir -p /root/Desktop && cp $A/$1.desktop /root/Desktop/ && chmod +x /root/Desktop/$1.desktop
}
web() { mk "$1" "$2" "firefox-esr --new-window $3" "$4"; }
web whatsapp "WhatsApp" https://web.whatsapp.com internet-chat
web facebook "Facebook" https://www.facebook.com internet-web-browser
web messenger "Messenger" https://www.facebook.com/messages internet-chat
web ads-manager "Meta Ads Manager" https://adsmanager.facebook.com x-office-spreadsheet
web business-suite "Meta Business Suite" https://business.facebook.com applications-office
web github "GitHub" https://github.com applications-development
web vercel "Vercel" https://vercel.com/dashboard web-browser
mk my-computer "My Computer" "thunar /" computer
mk file-manager "File Manager" "thunar /root" system-file-manager
cat > /usr/local/bin/install-claude <<'X'
#!/bin/bash
curl -fsSL https://claude.ai/install.sh | bash && grep -q '.local/bin' ~/.bashrc || echo 'export PATH="$HOME/.local/bin:$PATH"' >> ~/.bashrc
read -p "Done. Open a new Terminal and type: claude  (press Enter to close)"
X
chmod +x /usr/local/bin/install-claude
mk install-claude "Install Claude Code" install-claude utilities-terminal true
