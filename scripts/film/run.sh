#!/bin/bash
# run.sh <copy> <regex> [scale] [world|menu]: builds the filming copy from the project and records takes to film/out
# FILM_WORK: working folder outside the project; $1 in it is a copy of the project (gradle files and run/), film/ in it is a copy of this folder
set -eo pipefail
umask 077
P=$(cd "$(dirname "$0")/../.." && pwd -P)
S=$(cd "${FILM_WORK:?set the working folder}" && pwd -P)
SOURCE=$(cd "${PROJECT:-$P}" && pwd -P)
FF=${FFMPEG:-ffmpeg}
[[ ${1:-} =~ ^[[:alnum:]_-]+$ && -d "$S/$1" && ! -L "$S/$1" && -n ${2:-} ]] || { echo "Use a named filming copy in FILM_WORK and a scene pattern" >&2; exit 2; }
cd "$S/$1"
[[ $PWD != "$SOURCE" && $PWD != "$P" && -f gradlew && -f run/options.txt && ! -L run && ! -L run/options.txt && ! -L run/saves && ! -L run/config && ! -L run/servers.dat && ! -L film.log ]] || { echo "Expected a separate filming copy" >&2; exit 2; }
[[ -d "$SOURCE/src/water/java" && -d "$S/film/java" ]] || { echo "Incomplete filming inputs" >&2; exit 2; }

# Build the modified sources in a private directory. Never replace the copy's source tree.
stage=$(mktemp -d "$PWD/.film.XXXXXXXX")
F=
cleanup_film() {
    if [[ -n $F ]]; then kill "$F" 2>/dev/null || true; fi
    if [[ -e "$stage/previous" ]]; then
        echo "Retained the previous film world in $stage/previous" >&2
    elif [[ $stage == "$PWD"/.film.???????? ]]; then
        rm -rf -- "$stage"
    fi
}
trap cleanup_film EXIT
python3 -I "$P/scripts/film/prepare.py" "$stage" "$SOURCE" "$S/film/java" "${4:-world}"
ln -s "$PWD/run" "$stage/run"
mkdir -p "$S/film/out"
if [[ -n ${FRESH:-} ]]; then
    [[ -d "run/saves" && ! -L "run/saves/KRS Film" ]] || { echo "Expected a local recording world" >&2; exit 2; }
    cp -R "$S/B/run/saves/KRS Pokaz" "$stage/new-world"
    if [[ -e "run/saves/KRS Film" || -L "run/saves/KRS Film" ]]; then
        mv "run/saves/KRS Film" "$stage/previous"
    fi
    if ! mv "$stage/new-world" "run/saves/KRS Film"; then
        if [[ -e "$stage/previous" ]]; then mv "$stage/previous" "run/saves/KRS Film"; fi
        exit 1
    fi
    if [[ -d "$stage/previous" ]]; then mv "$stage/previous" "$stage/replaced"; fi
fi
Q="--quickPlaySingleplayer 'KRS Film'"
if [[ ${4:-} == menu ]]; then
    Q=""
    python3 -E "$P/scripts/film/fakeservers.py" run 900 &
    F=$!
    set -- "$1" "$2" "$3" "$4" "-Dkrs.film.menu=1"
fi
result=0
JAVA_TOOL_OPTIONS="-Dkrs.film=$2 -Dkrs.film.scale=${3:-2} -Dkrs.film.out=$S/film/${OUT:-out} -Dkrs.film.ffmpeg=$FF -Dkrs.film.nick=${NICK:-KRS} ${5:-}" timeout "${T:-560}" ./gradlew --project-dir "$stage" runClient --args="$Q --username ${NICK:-KRS} --width 480 --height 270" > film.log 2>&1 || result=$?
grep -E "error:|\.java:[0-9]+: |FILM|crashed|InvalidInj|Mixin apply|Exception" film.log | grep -viE "realms|SignedJWT|signer|authoriz|auth" | cut -c1-220 | tail -"${N:-25}" || true
echo KONIEC
exit "$result"
