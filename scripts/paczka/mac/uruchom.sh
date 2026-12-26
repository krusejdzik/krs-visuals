#!/bin/sh
# Instalator KRS Visuals dla macOS: cala praca jest w instalator.js obok, wykonuje go program z samego systemu.
cd "$(dirname "$0")/../Resources" || exit 1
exec /usr/bin/osascript -l JavaScript instalator.js "$PWD" "$@"
