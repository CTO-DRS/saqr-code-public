#!/bin/bash
# Saqr cloud desktop makeover (idempotent). Runs as the desktop user after cu/start.
V=1; M="$HOME/.saqr-desk"; [ "$(cat $M 2>/dev/null)" = "done$V" ] && exit 0
export DISPLAY=:0 HOME=${HOME:-/home/daytona}
# talk to the desktop's own session bus (the oldest one), never an autolaunched second bus
B=$(ls -tr /tmp/dbus-* 2>/dev/null | head -1); [ -n "$B" ] && export DBUS_SESSION_BUS_ADDRESS="unix:path=$B"
for i in $(seq 1 20); do pgrep -x xfsettingsd >/dev/null && pgrep -x xfce4-panel >/dev/null && break; sleep 1; done
q(){ xfconf-query -c "$1" -p "$2" --create -t "$3" -s "$4" 2>/dev/null; }
mkdir -p ~/.local/share/saqr ~/.local/share/xfce4/helpers ~/.config/xfce4 ~/.config/autostart
# --- 1. instant: wallpaper, dark theme, browser fix, keyboard
cat > ~/.local/share/saqr/wall.svg <<'SVG'
<svg xmlns="http://www.w3.org/2000/svg" width="1920" height="1200" viewBox="0 0 1920 1200">
<defs>
<radialGradient id="g1" cx="78%" cy="18%" r="70%"><stop offset="0" stop-color="#1F6F68" stop-opacity=".55"/><stop offset="1" stop-color="#0A0B0D" stop-opacity="0"/></radialGradient>
<radialGradient id="g2" cx="12%" cy="92%" r="60%"><stop offset="0" stop-color="#3B3F8F" stop-opacity=".35"/><stop offset="1" stop-color="#0A0B0D" stop-opacity="0"/></radialGradient>
<linearGradient id="b" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#0D0F12"/><stop offset="1" stop-color="#07080A"/></linearGradient>
</defs>
<rect width="1920" height="1200" fill="url(#b)"/><rect width="1920" height="1200" fill="url(#g1)"/><rect width="1920" height="1200" fill="url(#g2)"/>
<g fill="none" stroke="#3FC7B8" stroke-opacity=".10" stroke-width="2">
<circle cx="1500" cy="220" r="260"/><circle cx="1500" cy="220" r="420"/><circle cx="1500" cy="220" r="600"/></g>
<g transform="translate(960 640)" fill="#EDEEF0" fill-opacity=".07" font-family="Noto Sans Arabic, DejaVu Sans" text-anchor="middle">
<text font-size="220" font-weight="700">صقر</text><text y="90" font-size="40" letter-spacing="18">SAQR CLOUD</text></g>
</svg>
SVG
for mon in $(xfconf-query -c xfce4-desktop -l | grep -E "/last-image$|/image-path$"); do q xfce4-desktop "$mon" string "$HOME/.local/share/saqr/wall.svg"; done
for p in $(xfconf-query -c xfce4-desktop -l | grep -E "/image-style$"); do q xfce4-desktop "$p" int 5; done
for mon in $(xrandr --listmonitors 2>/dev/null | awk "NR>1{print \$NF}") screen 0; do for w in 0 1 2 3; do
  q xfce4-desktop /backdrop/screen0/monitor$mon/workspace$w/last-image string "$HOME/.local/share/saqr/wall.svg"
  q xfce4-desktop /backdrop/screen0/monitor$mon/workspace$w/image-style int 5
  q xfce4-desktop /backdrop/screen0/monitor$mon/workspace$w/color-style int 0
done; done
q xfce4-desktop /desktop-icons/style int 0
q xsettings /Net/ThemeName string Adwaita-dark
q xsettings /Gtk/FontName string "DejaVu Sans 10"
q xsettings /Xft/Antialias int 1; q xsettings /Xft/HintStyle string hintslight; q xsettings /Xft/RGBA string rgb
q xfwm4 /general/theme string Default-xhdpi
q xfwm4 /general/title_font string "DejaVu Sans Bold 10"
q xfwm4 /general/use_compositing bool true
q xfwm4 /general/show_frame_shadow bool true
q xfwm4 /general/button_layout string "O|HMC"
# browser: Chromium, dark, no first-run, works in the container
cat > ~/.local/share/xfce4/helpers/saqr-chromium.desktop <<'D'
[Desktop Entry]
NoDisplay=true
Version=1.0
Encoding=UTF-8
Type=X-XFCE-Helper
X-XFCE-Category=WebBrowser
X-XFCE-CommandsWithParameter=chromium --no-sandbox --no-first-run --password-store=basic --test-type --disable-quic --start-maximized --force-dark-mode --enable-features=WebUIDarkMode "%s"
Icon=chromium
Name=Chromium
X-XFCE-Commands=chromium --no-sandbox --no-first-run --password-store=basic --test-type --disable-quic --start-maximized --force-dark-mode --enable-features=WebUIDarkMode
D
printf 'WebBrowser=saqr-chromium\nTerminalEmulator=xfce4-terminal\nFileManager=thunar\n' > ~/.config/xfce4/helpers.rc
echo 'export CHROMIUM_FLAGS="$CHROMIUM_FLAGS --no-sandbox --no-first-run --password-store=basic --test-type --disable-quic --start-maximized --force-dark-mode --enable-features=WebUIDarkMode"' | sudo tee /etc/chromium.d/saqr >/dev/null
xdg-settings set default-web-browser chromium.desktop 2>/dev/null
# start page: the sites this machine can reach (free cloud tier = developer and AI sites only)
cat > ~/.local/share/saqr/start.html <<'H'
<!doctype html><html dir="rtl" lang="ar"><meta charset="utf-8"><title>صقر</title>
<style>body{margin:0;min-height:100vh;background:radial-gradient(1200px 600px at 80% 0,#12403b,#0a0b0d 60%);color:#edeef0;font-family:"Noto Sans Arabic","Noto Sans",sans-serif;display:flex;flex-direction:column;align-items:center}
h1{font-size:56px;margin:64px 0 4px}p{color:#a4aab3;margin:0 0 32px}
form{width:min(640px,90%)}input{width:100%;box-sizing:border-box;padding:16px 22px;border-radius:16px;border:1px solid #2a2f36;background:#14171b;color:#edeef0;font-size:18px;outline:none}
.g{display:grid;grid-template-columns:repeat(4,1fr);gap:14px;width:min(720px,92%);margin-top:28px}
a{display:block;padding:18px 10px;border-radius:16px;background:#14171bcc;border:1px solid #232830;color:#edeef0;text-decoration:none;text-align:center;font-size:15px}a:hover{border-color:#3fc7b8}
small{color:#6b7280;margin:36px 0}</style>
<h1>صقر</h1><p>كمبيوترك السحابي</p>
<form onsubmit="var v=this.q.value.trim();location.href=/^\S+\.\S+$/.test(v)?(v.match(/^https?:/)?v:'https://'+v):'https://github.com/search?q='+encodeURIComponent(v);return false"><input name="q" placeholder="اكتب عنواناً… مثل github.com" autofocus></form>
<div class="g"><a href="https://github.com">GitHub</a><a href="https://huggingface.co">Hugging Face</a><a href="https://gemini.google.com">Gemini</a><a href="https://chatgpt.com">ChatGPT</a>
<a href="https://claude.ai">Claude</a><a href="https://web.whatsapp.com">WhatsApp</a><a href="https://www.figma.com">Figma</a><a href="https://vercel.com">Vercel</a>
<a href="https://supabase.com">Supabase</a><a href="https://openrouter.ai">OpenRouter</a><a href="https://pypi.org">PyPI</a><a href="https://aistudio.google.com">AI Studio</a></div>
<small>Free cloud: developer and AI sites only. Full web needs a higher cloud tier.</small></html>
H
sudo mkdir -p /etc/chromium/policies/managed
printf '{"HomepageLocation":"file://%s/.local/share/saqr/start.html","HomepageIsNewTabPage":false,"RestoreOnStartup":4,"RestoreOnStartupURLs":["file://%s/.local/share/saqr/start.html"],"NewTabPageLocation":"file://%s/.local/share/saqr/start.html","ShowHomeButton":true,"DefaultBrowserSettingEnabled":false,"BrowserSignin":0,"PromotionalTabsEnabled":false}\n' "$HOME" "$HOME" "$HOME" | sudo tee /etc/chromium/policies/managed/saqr.json >/dev/null
setxkbmap -layout us,ar -option grp:alt_shift_toggle 2>/dev/null
q keyboard-layout /Default/XkbDisable bool false; q keyboard-layout /Default/XkbLayout string "us,ar"; q keyboard-layout /Default/XkbOptions/Group string grp:alt_shift_toggle
q xfce4-terminal /color-use-theme bool false
# --- 2. top bar: slim, dark; the bottom launcher bar gives way to a dock
q xfce4-panel /panels/panel-1/size uint 30
q xfce4-panel /panels/panel-1/icon-size uint 18
q xfce4-panel /panels/panel-1/background-style uint 1
q xfce4-panel /panels/panel-1/background-rgba string "rgba(10,11,13,0.82)" 2>/dev/null
xfconf-query -c xfce4-panel -p /panels/panel-1/background-rgba -t double -s 0.039 -t double -s 0.043 -t double -s 0.051 -t double -s 0.85 --create 2>/dev/null
q xfce4-panel /panels/dark-mode bool true
echo "done-instant" > "$M"
xfdesktop --reload >/dev/null 2>&1 &
# --- 3. background: modern theme, icons, Arabic fonts, dock
(
export DEBIAN_FRONTEND=noninteractive
sudo apt-get update -qq >/dev/null 2>&1
inst(){ for t in 1 2 3; do sudo apt-get install -y -qq --no-install-recommends "$@" >/dev/null 2>&1 && return 0; sleep 3; done; return 1; }
inst arc-theme papirus-icon-theme; inst plank; inst fonts-noto-core fonts-noto-ui-core
if [ -d /usr/share/themes/Arc-Dark ]; then
  q xsettings /Net/ThemeName string Arc-Dark; q xfwm4 /general/theme string Arc-Dark
fi
[ -d /usr/share/icons/Papirus-Dark ] && q xsettings /Net/IconThemeName string Papirus-Dark
if fc-list | grep -q "Noto Sans"; then
  q xsettings /Gtk/FontName string "Noto Sans 10"; q xfwm4 /general/title_font string "Noto Sans Bold 10"
fi
if command -v plank >/dev/null; then
  L=~/.config/plank/dock1/launchers; mkdir -p $L
  for a in chromium xfce4-terminal thunar org.xfce.mousepad xfce-settings-manager; do
    f=/usr/share/applications/$a.desktop; [ -f $f ] || continue
    printf '[PlankDockItemPreferences]\nLauncher=file://%s\n' "$f" > $L/$a.dockitem
  done
  printf '[Desktop Entry]\nType=Application\nName=Plank\nExec=plank\n' > ~/.config/autostart/plank.desktop
  # drop the old bottom bar, keep the top bar
  xfconf-query -c xfce4-panel -p /panels -t int -s 1 -a 2>/dev/null
  xfce4-panel -r >/dev/null 2>&1 &
  sleep 1
  gsettings set net.launchpad.plank.dock.settings:/net/launchpad/plank/docks/dock1/ theme Transparent 2>/dev/null
  gsettings set net.launchpad.plank.dock.settings:/net/launchpad/plank/docks/dock1/ icon-size 44 2>/dev/null
  gsettings set net.launchpad.plank.dock.settings:/net/launchpad/plank/docks/dock1/ zoom-enabled true 2>/dev/null
  gsettings set net.launchpad.plank.dock.settings:/net/launchpad/plank/docks/dock1/ zoom-percent 130 2>/dev/null
  setsid plank >/dev/null 2>&1 < /dev/null &
fi
xfdesktop --reload >/dev/null 2>&1
echo "done$V" > "$M"
) >/dev/null 2>&1 < /dev/null &
disown 2>/dev/null
echo SAQR_DESK_STARTED
