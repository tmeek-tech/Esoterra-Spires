#!/bin/bash
# A look at a city without the game. Needs a JDK 17, gcc, and Python with numpy and Pillow, and two things named first:
#   export GSON=/path/to/gson-2.10.1.jar
#   export LOOK_ASSETS=/x/minecraft/assets:/x/create/assets:...   the unpacked assets of the game and of every mod whose blocks are to be seen
#
#   look.sh build                                       compiles the planner, the preview and the ray tracer into run/
#   look.sh run Main args                               runs a preview, as com.esoterra.spires.city.LookPlan run/lands/mine /tmp/city 4 200 270
#   look.sh world /path/to/world x0 z0 x1 z1 y0 y1 OUT  takes a stretch of a real world instead
#   look.sh blocks /tmp/city                            finds the blocks that a preview used, and their pictures
#   look.sh shot /tmp/city out.png w h cam...           draws it (render.c says what cam is; LOOK_GAME=1 for light as the game has it)
cd "$(dirname "$0")/../.."
case $1 in
build) mkdir -p run/out && javac -nowarn -cp "$GSON" -d run/out $(find src/main/java/com/esoterra/spires/city src/preview/java -name '*.java') &&
       gcc -O3 -march=native -ffast-math -fopenmp -o run/render tools/look/render.c -lm ;;
run) shift; java -Xmx3g -cp "run/out:src/main/resources:$GSON" "$@" ;;
world) shift; python3 tools/look/world.py "$@" ;;
blocks) python3 tools/look/blocks.py "$2.forms" "$2" ;;
shot) shift; c=$1; out=$2; shift 2; run/render "$c.vox" "$c.txt" run/shot.ppm "$@" &&
      python3 -c "from PIL import Image; Image.open('run/shot.ppm').save('$out')" ;;
*) sed -n '2,10p' "$0" ;;
esac
