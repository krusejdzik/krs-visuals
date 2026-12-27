#!/bin/bash
# run.sh <copy> <regex> [scale] [world|menu]: builds the filming copy from the project and records takes to film/out
# FILM_WORK: working folder outside the project; $1 in it is a copy of the project (gradle files and run/), film/ in it is a copy of this folder
P=$(cd "$(dirname "$0")/../.." && pwd); S=${FILM_WORK:?set the working folder}; FF=${FFMPEG:-ffmpeg}
cd $S/$1 && rm -rf src && cp -r ${PROJECT:-$P}/src . && cp -r $S/film/java/. src/main/java/
grep -rlE "System\.(nanoTime|currentTimeMillis)\(\)" src/main/java --include=*.java | grep -v "/dev/" | xargs sed -i -E 's/System\.(nanoTime|currentTimeMillis)\(\)/pl.krs.visuals.dev.Clock.\1()/g'
sed -i 's/pl.krs.visuals.dev.Showcase.init();/pl.krs.visuals.dev.Showcase.init(); pl.krs.visuals.dev.Film.init();/' src/main/java/pl/krs/visuals/KrsVisuals.java
sed -i '0,/"HideBodyMixin"/s//"QuietWindow", "FilmClockMixin", "FilmLoopMixin", "FilmCameraMixin", "FilmFovMixin", "FilmHudMixin", "HideBodyMixin"/' src/main/resources/krsvisuals.mixins.json
sed -i -E 's/pauseOnLostFocus:true/pauseOnLostFocus:false/; s/^fullscreen:true/fullscreen:false/; s/^soundCategory_master:.*/soundCategory_master:0.0/; s/^bobView:.*/bobView:false/; s/^gamma:.*/gamma:1.0/; s/^renderClouds:.*/renderClouds:"true"/; s/^renderDistance:.*/renderDistance:14/; s/^maxFps:.*/maxFps:260/; s/^inactivityFpsLimit:.*/inactivityFpsLimit:"minimized"/; s/^lang:.*/lang:pl_pl/' run/options.txt
mkdir -p $S/film/out
[ -n "$FRESH" ] && rm -rf "run/saves/KRS Film" && cp -r "$S/B/run/saves/KRS Pokaz" "run/saves/KRS Film"
Q="--quickPlaySingleplayer 'KRS Film'"; [ "$4" = menu ] && { Q=""; sed -i "s/^name=.*/name=Dolina wisni/" run/config/krsvisuals-menu.properties; python $S/fakeservers.py run 900 & F=$!; set -- "$1" "$2" "$3" "$4" "-Dkrs.film.menu=1"; }
JAVA_TOOL_OPTIONS="-Dkrs.film=$2 -Dkrs.film.scale=${3:-2} -Dkrs.film.out=$S/film/${OUT:-out} -Dkrs.film.ffmpeg=$FF -Dkrs.film.nick=${NICK:-KRS} $5" timeout ${T:-560} ./gradlew runClient --args="$Q --username ${NICK:-KRS} --width 480 --height 270" > film.log 2>&1
[ -n "$F" ] && kill $F 2>/dev/null
grep -E "error:|\.java:[0-9]+: |FILM|crashed|InvalidInj|Mixin apply|Exception" film.log | grep -viE "realms|SignedJWT|signer|authoriz|auth" | cut -c1-220 | tail -${N:-25}; echo KONIEC
