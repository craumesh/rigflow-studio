#!/usr/bin/env bash
# RigFlow release build script (pure JDK javac + jar; JDK 25 by default, see JAVA_RELEASE)
# Usage: ./build.sh [app|launcher|all|test|test-only|gui-test|smoke|dist|dist-smoke|dist-unix|runtime-sdk|train-aot|regress]   (default: all)
#   smoke       build both jars, then run the *SmokeTest classes, which start rigflow-launcher.jar with -jar in
#               command line mode (export, pack, unpack) as it is shipped
#   dist        build both jars, then the Windows distribution folder build/dist/RigFlow: a jlink runtime (runtime/),
#               the two jars, fonts/, RigFlow.bat (editor, javaw) and RigFlow-console.bat (command line mode, java)
#   dist-smoke  build dist, then run the *SmokeTest classes with its runtime and jars (DistSmokeTest included)
#   dist-unix   build both jars, then a Linux/macOS bundle with RigFlow.sh and RigFlow-headless.sh
#   runtime-sdk package the embeddable runtime and cross-engine exporter classes into build/libs/rigflow-runtime.jar
#   train-aot   generate an optional JDK 25 AOT cache (build/libs/rigflow.aot)
#   test        build the app, then compile and run the unit tests (test-only skips the app build)
#   gui-test    run the *GuiTest classes against the real editor (needs the app built; default the JDK's java)
#   regress [selectors]   one command for the regression tests, whole or in part: builds what the picked kinds need,
#               compiles the tests into the run folder, splits the GUI tests over several JVMs (units), runs the units side by
#               side and judges the results against src/app/src/test/resources/regression/baseline.txt.
#               PerfBaselineGuiTest is never run by it. Selectors (several given: only what matches all of them):
#                 --kind unit,gui,smoke,dist   the kinds (default: all four; dist needs the distribution folder)
#                 --class A,B                  classes whose name contains A or B
#                 --no-screen                  leaves out the tests that show windows on the screen (regression/screen-tests.txt)
#                 --units-from <folder|file>   runs the units of an earlier run (its units.txt) as they were; no other selector
#                 --jobs N                     GUI units run side by side (default 6)
#                 --no-build                   does not build the app, launcher and distribution first
#               Results: build/regression/<run id>/ (summary.txt, summary.json, units.txt, each unit's out.log and
#               results.txt) and build/regression/latest.json; the 5 newest run folders are kept.
#               Exit code: 0 no new failure or new skip, 1 a new failure or skip, 2 a usage error.
#               Examples:  ./build.sh regress                       all tests
#                          ./build.sh regress --kind unit,smoke     unit and smoke tests
#                          ./build.sh regress --kind gui --no-screen   the GUI tests that show no window on the screen
#
# GUI desktop builds ship Windows x64 LWJGL natives in libs/lwjgl (optional Linux/macOS natives can be placed in
# libs/lwjgl-linux or libs/lwjgl-macos). Headless CLI, MCP, and unit tests run on JDK 25 across Windows, Linux, and macOS.
#
# Third-party jars for the app live in libs/ (for example libs/lwjgl). They are put on the compile
# classpath and their contents (classes and the native libraries inside *-natives-*.jar) are bundled
# into build/libs/rigflow.jar, so the launcher still loads a single jar.
set -euo pipefail

# Windows-form path (G:/...) under Git Bash/MSYS so the Windows JDK can read classpath entries.
HERE="$(cd "$(dirname "$0")" && (pwd -W 2>/dev/null || pwd))"
CP_SEP=":"
case "$(uname -s 2>/dev/null || echo unknown)" in
  MINGW*|MSYS*|CYGWIN*) CP_SEP=";" ;;
esac
DEFAULT_JDK_BIN=""
if [ -n "${JAVA_HOME:-}" ]; then
  DEFAULT_JDK_BIN="$(cygpath -u "$JAVA_HOME" 2>/dev/null || echo "$JAVA_HOME")/bin"
fi
JAVAC="${JAVAC:-${DEFAULT_JDK_BIN:+$DEFAULT_JDK_BIN/javac}}"
JAVAC="${JAVAC:-$(command -v javac 2>/dev/null || echo javac)}"
JAR="${JAR:-${DEFAULT_JDK_BIN:+$DEFAULT_JDK_BIN/jar}}"
JAR="${JAR:-$(command -v jar 2>/dev/null || echo jar)}"
# Class file target, passed as --release (default 25). The code uses Java 25 and LWJGL FFM paths.
JAVA_RELEASE="${JAVA_RELEASE:-25}"
RELEASE_FLAGS=(--release "$JAVA_RELEASE")
# JVM options for direct test JVMs on Java 25: native access, LWJGL FFM memory backend, and compact object headers.
# The launcher jar's manifest carries Enable-Native-Access and Launcher.main sets org.lwjgl.system.memoryBackend.
JVM_FLAGS=(--enable-native-access=ALL-UNNAMED -Dorg.lwjgl.system.memoryBackend=ffm -XX:+UseCompactObjectHeaders)
TARGET="${1:-all}"
LIBS="$HERE/libs"

mkdir -p "$HERE/build/logs" "$HERE/build/libs"
rc=0

# Jars in libs/ (sorted for reproducible builds).
lib_jars() {
  if [ -d "$LIBS" ]; then
    find "$LIBS" -name '*.jar' | sort
  fi
}

compile() {
  local name="$1"
  local src="$HERE/src/$1/src/main/java"
  local res="$HERE/src/$1/src/main/resources"
  local out="$HERE/build/classes/$1"
  local log="$HERE/build/logs/$1-javac.log"
  local artifact="rigflow"
  if [ "$name" = "launcher" ]; then
    artifact="rigflow-launcher"
  fi

  rm -rf "$out"
  mkdir -p "$out"

  local cp="."
  if [ "$name" = "app" ]; then
    local jar
    while IFS= read -r jar; do
      case "$jar" in *-natives-*) ;; *) cp="$cp$CP_SEP$jar" ;; esac
    done < <(lib_jars)
    # Bundle third-party jars first so javac output overwrites any class with the same name (the app
    # must never be shadowed by a library class). Manifests, jar indexes and module descriptors are dropped. The
    # multi-release variants (META-INF/versions, LWJGL's Java 25 FFM calls and memory backends) stay: the app jar's
    # manifest says Multi-Release: true. A class directory ignores them, so tests run from the jar. A variant takes
    # precedence over a class of the same name at the top of the jar, so an app class patching one of them (today
    # none: only org/lwjgl/system classes have variants) would be shadowed on Java 25; patch the variant instead.
    while IFS= read -r jar; do
      (cd "$out" && "$JAR" xf "$jar")
    done < <(lib_jars)
    rm -rf "$out/META-INF/MANIFEST.MF" "$out/META-INF/INDEX.LIST" "$out/module-info.class"
    find "$out/META-INF/versions" -name module-info.class -delete 2>/dev/null || true
  fi

  (cd "$src" && find . -name '*.java' | sed 's#^\./##' | sort > "$HERE/build/logs/$name-sources.txt")

  set +e
  (cd "$src" && "$JAVAC" -J-Xmx3g -encoding UTF-8 -nowarn -proc:none \
      "${RELEASE_FLAGS[@]}" -sourcepath . -classpath "$cp" -d "$out" \
      @"$HERE/build/logs/$name-sources.txt" > "$log" 2>&1)
  local st=$?
  set -e

  local errs
  errs=$(grep -c ': error:' "$log" || true)
  echo "[$name] javac exit=$st errors=$errs (log: $log)"
  if [ "$st" -ne 0 ]; then
    rc=1
    return
  fi


  rm -f "$HERE/build/libs/$artifact.jar"
  if [ -d "$res" ]; then
    (cd "$res" && tar cf - --exclude='./META-INF/MANIFEST.MF' --exclude='META-INF/MANIFEST.MF' .) | (cd "$out" && tar xf -)
  fi

  if [ -f "$res/META-INF/MANIFEST.MF" ]; then
    "$JAR" cfm "$HERE/build/libs/$artifact.jar" "$res/META-INF/MANIFEST.MF" -C "$out" .
  else
    "$JAR" cf "$HERE/build/libs/$artifact.jar" -C "$out" .
  fi
  echo "[$name] jar: $HERE/build/libs/$artifact.jar"
  # The editor's TrueType fonts (Unicode, Korean, Japanese, Chinese; OFL) go in fonts/ next to the jars, where the
  # editor looks for them (FontMetricsCache.getFontFile), as in the installed layout.
  if [ "$name" = "app" ] && [ -d "$HERE/fonts" ]; then
    rm -rf "$HERE/build/libs/fonts"
    cp -r "$HERE/fonts" "$HERE/build/libs/fonts"
  fi
}

# The folder of the jars the tests run: RIGFLOW_JARS, or build/libs.
test_jars() {
  local jars="${RIGFLOW_JARS:-$HERE/build/libs}"
  cygpath -m "$jars" 2>/dev/null || echo "$jars"
}

# Compiles src/app/src/test/java (+ resources) into $1 against build/classes/app (log $2), after checking that the jar
# the tests run from is there and not older than build/classes/app. Sets rc=1 and returns 1 on a failure.
compile_tests() {
  local out="$1" log="$2"
  local src="$HERE/src/app/src/test/java"
  local res="$HERE/src/app/src/test/resources"
  if [ ! -d "$HERE/build/classes/app" ]; then
    echo "[test] build/classes/app is missing; run ./build.sh app first"
    rc=1
    return 1
  fi
  # Tests compile against build/classes/app and run from the app jar: a class directory ignores the jar's
  # multi-release variants (LWJGL's Java 25 classes), so only the jar runs the editor the way it ships.
  # RIGFLOW_JARS=<folder> runs them with that folder's rigflow.jar (and rigflow-launcher.jar for PerfBaselineGuiTest),
  # e.g. a build of an earlier commit to compare performance.
  local jars
  jars=$(test_jars)
  if [ ! -f "$jars/rigflow.jar" ]; then
    echo "[test] $jars/rigflow.jar is missing; run ./build.sh app first"
    rc=1
    return 1
  fi
  if [ -z "${RIGFLOW_JARS:-}" ] && [ -n "$(find "$HERE/build/classes/app" -name '*.class' -newer "$jars/rigflow.jar" -print -quit)" ]; then
    # A failed app build leaves new classes and the previous jar: the tests would run old code.
    echo "[test] build/classes/app has classes newer than $jars/rigflow.jar; run ./build.sh app"
    rc=1
    return 1
  fi
  rm -rf "$out"
  mkdir -p "$out"
  local sources="$out.sources.txt"
  (cd "$src" && find . -name '*.java' | sed 's#^\./##' | sort > "$sources")
  set +e
  (cd "$src" && "$JAVAC" -encoding UTF-8 -nowarn -proc:none "${RELEASE_FLAGS[@]}" -sourcepath . \
      -classpath "$HERE/build/classes/app" -d "$out" @"$sources" > "$log" 2>&1)
  local st=$?
  set -e
  rm -f "$sources"
  echo "[test] javac exit=$st errors=$(grep -c ': error:' "$log" || true) (log: $log)"
  if [ "$st" -ne 0 ]; then
    rc=1
    return 1
  fi
  if [ -d "$res" ]; then
    (cd "$res" && tar cf - .) | (cd "$out" && tar xf -)
  fi
}

# How a test JVM of one kind starts: LAUNCH_JAVA, LAUNCH_ENV (NAME=value), LAUNCH_ARGS (JVM options and properties)
# and LAUNCH_JARS (the folder of the rigflow.jar on its class path). Both run_tests and regress start test JVMs from it.
#   unit   the JDK's java (TEST_JAVA picks another), JVM_FLAGS, the jars of test_jars
#   gui    as unit, plus the GUI properties below
#   smoke  as unit, plus the smoke properties (RIGFLOW_DIST_SMOKE: those of a distribution folder)
#   dist   smoke with the distribution folder's runtime and jars
test_launch() {
  local kind="$1"
  if [ "$kind" = "dist" ]; then
    TEST_JAVA="$DIST_FOLDER/runtime/bin/java.exe" RIGFLOW_JARS="$DIST_FOLDER" RIGFLOW_DIST_SMOKE="$DIST_FOLDER" test_launch smoke
    return
  fi
  LAUNCH_JAVA="${TEST_JAVA:-$(dirname "$JAVAC")/java}"
  LAUNCH_JARS=$(test_jars)
  # OpenAL Soft's null backend: the GUI tests exercise audio without sound reaching the speakers.
  LAUNCH_ENV=(ALSOFT_DRIVERS=null)
  # The test JVM runs with -cp, where manifest attributes do not apply, so it gets JVM_FLAGS here.
  LAUNCH_ARGS=("${JVM_FLAGS[@]}" "-Drigflow.jars=$LAUNCH_JARS")
  if [ "$kind" = "gui" ]; then
    # GUI tests start the real editor: hidden window, a throwaway user.home (prefs, logs; the extracted natives go to %TEMP%/.rigflow/<user>, not into it) so the
    # user's own settings are untouched, and HTTP(S) sent to a closed local port so any request fails fast
    # instead of reaching the network.
    # English UI so tests can find widgets by their English text (a fresh profile follows the system language).
    # GUI_LANGUAGE/GUI_COUNTRY (e.g. ko KR) run them in another language, with that language's UI font, to look at
    # screenshots as those users see them; tests that match English text may then fail.
    LAUNCH_ARGS=("${JVM_FLAGS[@]}" -Drigflow.gui=true -Drigflow.test.hiddenWindow=true "-Duser.home=$HERE/build/gui-test-home"
      "-Duser.language=${GUI_LANGUAGE:-en}" "-Duser.country=${GUI_COUNTRY:-US}"
      "-Drigflow.fonts=$HERE/fonts"
      -Dhttp.proxyHost=127.0.0.1 -Dhttp.proxyPort=9 -Dhttps.proxyHost=127.0.0.1 -Dhttps.proxyPort=9)
  fi
  if [ "$kind" = "smoke" ]; then
    # Smoke tests start build/libs/rigflow-launcher.jar with -jar in child JVMs (without JVM_FLAGS: the manifests
    # must carry them), the way the editor is shipped. dist-smoke gives the distribution folder (RIGFLOW_DIST_SMOKE): its jars,
    # and DistSmokeTest runs its scripts.
    LAUNCH_ARGS+=(-Drigflow.smoke=true "-Drigflow.smoke.jars=${RIGFLOW_DIST_SMOKE:-$HERE/build/libs}")
    if [ -n "${RIGFLOW_DIST_SMOKE:-}" ]; then
      LAUNCH_ARGS+=("-Drigflow.dist=$RIGFLOW_DIST_SMOKE")
    fi
  fi
}

# Unit tests: src/app/src/test/java (+ resources) against build/classes/app, run by the bundled TestRunner.
# TEST_JAVA picks the JVM (default: the JDK's java), e.g. the distribution runtime build/dist/RigFlow/runtime/bin/java.exe.
# TEST_FILTER limits the run to test classes whose name contains it.
run_tests() {
  local out="$HERE/build/classes/test"
  compile_tests "$out" "$HERE/build/logs/test-javac.log" || return 0
  local kind=unit
  if [ "${GUI_TESTS:-}" = "1" ]; then kind=gui; fi
  if [ "${SMOKE_TESTS:-}" = "1" ]; then kind=smoke; fi
  test_launch "$kind"
  if [ "$kind" = "gui" ]; then
    rm -rf "$HERE/build/gui-test-home"
    mkdir -p "$HERE/build/gui-test-home"
  fi
  set +e
  env "${LAUNCH_ENV[@]}" "$LAUNCH_JAVA" "${LAUNCH_ARGS[@]}" -cp "$out$CP_SEP$LAUNCH_JARS/rigflow.jar" org.rigflow.test.TestRunner "$out" ${TEST_FILTER:+"$TEST_FILTER"}
  local st=$?
  set -e
  if [ "$st" -ne 0 ]; then
    rc=1
  fi
}

# Writes how a test JVM of one kind starts (test_launch) as the lines Regress reads: java=, cp=, env=, arg=.
write_launch() {
  test_launch "$1"
  echo "java=$(cygpath -m "$LAUNCH_JAVA" 2>/dev/null || echo "$LAUNCH_JAVA")"
  echo "cp=$LAUNCH_JARS/rigflow.jar"
  local e a
  for e in "${LAUNCH_ENV[@]}"; do echo "env=$e"; done
  for a in "${LAUNCH_ARGS[@]}"; do echo "arg=$a"; done
}

# One command for the regression tests, whole or in part (see the Regress class for the selectors): builds what the
# picked kinds need (not with --no-build), compiles the tests into the run folder build/regression/<run id>, writes how
# each kind starts, then runs Regress, which splits, runs and judges the tests and writes the summary.
regress() {
  local nobuild=0 kinds="" units_from="" prev=""
  local a
  for a in "$@"; do
    if [ "$a" = "--no-build" ]; then nobuild=1; fi
    if [ "$prev" = "--kind" ]; then kinds="$a"; fi
    if [ "$prev" = "--units-from" ]; then units_from="$a"; fi
    prev="$a"
  done
  local need_dist=0
  if [ -n "$units_from" ]; then
    local units_file="$units_from"
    if [ -d "$units_file" ]; then units_file="$units_file/units.txt"; fi
    if grep -qE '^unit [^ ]+ dist$' "$units_file" 2>/dev/null; then need_dist=1; fi
  elif [ -z "$kinds" ] || [[ ",$kinds," == *",dist,"* ]]; then
    need_dist=1
  fi
  # The arguments are checked before the build, so a wrong one ends the command at once: Regress compiles alone (it
  # uses only the JDK) in about a second.
  # Its own folder for each command, deleted after the check, so regress commands can start side by side.
  mkdir -p "$HERE/build/classes" "$HERE/build/logs"
  local check_dir check_log
  check_dir=$(mktemp -d "$HERE/build/classes/regress-check.XXXXXX")
  check_log="$HERE/build/logs/$(basename "$check_dir")-javac.log" # kept only when Regress does not compile
  trap 'rm -rf "$check_dir" "$check_log"; exit 130' INT TERM
  if ! "$JAVAC" -nowarn -encoding UTF-8 -d "$check_dir" -sourcepath "$HERE/src/app/src/test/java" \
      "$HERE/src/app/src/test/java/org/rigflow/test/Regress.java" > "$check_log" 2>&1; then
    trap - INT TERM
    rm -rf "$check_dir"
    echo "[regress] Regress does not compile (it and the classes it uses must need only the JDK); see $check_log"
    rc=1
    return
  fi
  local st
  set +e
  "$(dirname "$JAVAC")/java" -cp "$check_dir" org.rigflow.test.Regress \
      --check "$HERE/src/app/src/test/resources/regression" --sources "$HERE/src/app/src/test/java" -- "$@"
  st=$?
  set -e
  trap - INT TERM
  rm -rf "$check_dir" "$check_log"
  if [ "$st" -ne 0 ]; then
    rc=$st
    return
  fi
  if [ "$nobuild" -eq 0 ]; then
    compile launcher; compile app
    if [ "$rc" -eq 0 ] && [ "$need_dist" -eq 1 ]; then dist; fi
    if [ "$rc" -ne 0 ]; then return; fi
  elif [ "$need_dist" -eq 1 ] && [ ! -x "$DIST_FOLDER/runtime/bin/java.exe" ]; then
    echo "[regress] --no-build and no distribution folder at $DIST_FOLDER; run ./build.sh dist"
    rc=1
    return
  fi
  local root="$HERE/build/regression" id run_dir
  mkdir -p "$root"
  id=$(date +%Y%m%d-%H%M%S)
  run_dir="$root/$id"
  local n=1
  while ! mkdir "$run_dir" 2>/dev/null; do n=$((n + 1)); run_dir="$root/$id-$n"; done
  # Until Regress holds the folder's lock: an interrupted compile marks the folder as ended too.
  trap 'echo "interrupted before the run started" > "$run_dir/not-run.txt"; exit 130' INT TERM
  if ! compile_tests "$run_dir/classes" "$run_dir/test-javac.log"; then
    trap - INT TERM
    # Marks the folder as ended, so a later run prunes it (a folder with neither this nor a lock or summary is taken
    # for one still being compiled).
    echo "the test sources did not compile; see test-javac.log" > "$run_dir/not-run.txt"
    return 0
  fi
  local kind
  for kind in unit gui smoke dist; do
    if [ "$kind" = "dist" ] && [ ! -x "$DIST_FOLDER/runtime/bin/java.exe" ]; then continue; fi
    write_launch "$kind" > "$run_dir/launch-$kind.txt"
  done
  trap - INT TERM
  set +e
  "$(dirname "$JAVAC")/java" -cp "$run_dir/classes$CP_SEP$(test_jars)/rigflow.jar" org.rigflow.test.Regress \
      --run-dir "$run_dir" --classes-dir "$run_dir/classes" --launch-dir "$run_dir" --root "$HERE" -- "$@"
  local st=$?
  set -e
  if [ "$st" -ne 0 ]; then
    rc=$st
  fi
}

# Modules of the distribution's runtime. jdeps finds the first four in the jars (dist checks that it finds no other);
# the rest are reached by name, which jdeps does not see: jdk.unsupported (NioFileWatcher's
# com.sun.nio.file.ExtendedWatchEventModifier), java.logging (Editor sets java.util.logging.config.class),
# jdk.localedata (locale data beyond English) and jdk.accessibility (AWT loads the assistive technology named in
# ~/.accessibility.properties, e.g. the Java Access Bridge, and fails to start without its provider).
DIST_MODULES="java.base,java.desktop,java.prefs,java.logging,jdk.unsupported,jdk.localedata,jdk.accessibility"
DIST_FOLDER="$HERE/build/dist/RigFlow"

# build/dist/RigFlow: built in RigFlow.new, then swapped in, so a failed build or a folder in use (a running editor
# keeps its files open) leaves the previous folder whole.
dist() {
  local bin
  bin="$(dirname "$JAVAC")"
  if [ ! -e "$bin/jlink" ] && [ ! -e "$bin/jlink.exe" ]; then
    echo "[dist] no jlink next to $JAVAC; dist needs a JDK 25 JAVAC"
    rc=1
    return
  fi
  if [ "$JAVA_RELEASE" -lt 25 ]; then
    echo "[dist] JAVA_RELEASE=$JAVA_RELEASE; the distribution runs LWJGL's Java 25 path and needs JAVA_RELEASE 25 or later"
    rc=1
    return
  fi
  local root="$HERE/build/dist"
  local new="$root/RigFlow.new" old="$root/RigFlow.old"
  mkdir -p "$root"
  if ! rm -rf "$new" "$old"; then
    echo "[dist] cannot delete $new or $old left by an earlier dist (a program started from it may still run)"
    rc=1
    return
  fi
  # A jar needing a module outside DIST_MODULES would fail at run time (NoClassDefFoundError), so it stops here.
  local jar deps module out
  for jar in rigflow-launcher.jar rigflow.jar; do
    if ! out=$("$bin/jdeps" --multi-release "$JAVA_RELEASE" --ignore-missing-deps --print-module-deps "$HERE/build/libs/$jar" 2>&1); then
      echo "[dist] jdeps failed on $jar:"
      echo "$out"
      rc=1
      return
    fi
    deps=$(echo "$out" | tail -1)
    for module in ${deps//,/ }; do
      case ",$DIST_MODULES," in
        *",$module,"*) ;;
        *) echo "[dist] $jar needs module $module, which is not in DIST_MODULES (jdeps: $deps)"; rc=1; return ;;
      esac
    done
    echo "[dist] $jar modules: $deps"
  done
  # Links from the running JDK image (JEP 493; the JDK has no jmods). --generate-cds-archive adds the class data
  # sharing archive the JDK itself ships, so the editor starts as it does on the JDK.
  if ! "$bin/jlink" --add-modules "$DIST_MODULES" --strip-debug --no-header-files --no-man-pages --compress zip-6 \
      --generate-cds-archive --output "$new/runtime" > "$HERE/build/logs/jlink.log" 2>&1; then
    echo "[dist] jlink failed (log: $HERE/build/logs/jlink.log)"
    rc=1
    return
  fi
  cp "$HERE/build/libs/rigflow-launcher.jar" "$HERE/build/libs/rigflow.jar" "$new/"
  cp -r "$HERE/build/libs/fonts" "$new/fonts"
  if [ "${RIGFLOW_BUILD_AOT:-0}" = "1" ]; then
    local dist_java="$new/runtime/bin/java.exe"
    if [ ! -e "$dist_java" ]; then dist_java="$new/runtime/bin/java"; fi
    echo "[dist] RIGFLOW_BUILD_AOT=1: generating optional AOT cache"
    "$dist_java" -XX:+UseCompactObjectHeaders -XX:AOTCacheOutput="$new/rigflow.aot" \
      -jar "$new/rigflow-launcher.jar" --version || echo "[dist] warning: AOT cache generation failed (continuing without rigflow.aot)"
  fi
  # cmd scripts with CRLF line ends. No JVM options: the launcher jar's manifest and Launcher.main set them.
  # RigFlow.bat starts the editor with javaw (no console window stays open); RigFlow-console.bat runs command line
  # mode (--export, --pack, --help, ...) with java, so its output shows in the console and its exit code returns.
  printf '%s\r\n' '@echo off' 'if exist "%~dp0rigflow.aot" (' '  start "" "%~dp0runtime\bin\javaw.exe" -XX:+UseCompactObjectHeaders "-XX:AOTCache=%~dp0rigflow.aot" -jar "%~dp0rigflow-launcher.jar" %*' ') else (' '  start "" "%~dp0runtime\bin\javaw.exe" -XX:+UseCompactObjectHeaders -jar "%~dp0rigflow-launcher.jar" %*' ')' > "$new/RigFlow.bat"
  printf '%s\r\n' '@echo off' 'if exist "%~dp0rigflow.aot" (' '  "%~dp0runtime\bin\java.exe" -XX:+UseCompactObjectHeaders "-XX:AOTCache=%~dp0rigflow.aot" -jar "%~dp0rigflow-launcher.jar" %*' ') else (' '  "%~dp0runtime\bin\java.exe" -XX:+UseCompactObjectHeaders -jar "%~dp0rigflow-launcher.jar" %*' ')' 'exit /b %ERRORLEVEL%' > "$new/RigFlow-console.bat"
  if [ -e "$DIST_FOLDER" ] && ! mv -T "$DIST_FOLDER" "$old"; then
    echo "[dist] cannot move $DIST_FOLDER aside (a program started from it may still run); the new folder is $new"
    rc=1
    return
  fi
  if ! mv -T "$new" "$DIST_FOLDER"; then
    rc=1
    if [ ! -e "$old" ]; then
      echo "[dist] cannot rename $new to $DIST_FOLDER; the new folder is left as $new"
    elif mv -T "$old" "$DIST_FOLDER"; then
      echo "[dist] cannot rename $new to $DIST_FOLDER; the previous folder is back, the new one is left as $new"
    else
      echo "[dist] cannot rename $new to $DIST_FOLDER, nor move the previous folder back: it is $old, the new one $new"
    fi
    return
  fi
  if ! rm -rf "$old"; then
    echo "[dist] warning: cannot delete $old; the next dist deletes it"
  fi
  echo "[dist] $DIST_FOLDER ($(du -sh "$DIST_FOLDER" | cut -f1))"
}

dist_unix() {
  local bin
  bin="$(dirname "$JAVAC")"
  if [ ! -e "$bin/jlink" ]; then
    bin="$(dirname "$(command -v jlink || echo /usr/bin/jlink)")"
  fi
  if [ ! -e "$bin/jlink" ]; then
    echo "[dist-unix] no jlink found; dist-unix needs JDK 25"
    rc=1
    return
  fi
  local unix_dist="$HERE/build/dist/RigFlow-unix"
  local new="$HERE/build/dist/RigFlow-unix.new"
  rm -rf "$new"
  mkdir -p "$HERE/build/dist" "$HERE/build/logs"
  if ! "$bin/jlink" --add-modules "$DIST_MODULES" --strip-debug --no-header-files --no-man-pages --compress zip-6 \
      --generate-cds-archive --output "$new/runtime" > "$HERE/build/logs/jlink-unix.log" 2>&1; then
    echo "[dist-unix] jlink failed (log: $HERE/build/logs/jlink-unix.log)"
    rc=1
    return
  fi
  cp "$HERE/build/libs/rigflow-launcher.jar" "$HERE/build/libs/rigflow.jar" "$new/"
  if [ -d "$HERE/build/libs/fonts" ]; then
    cp -r "$HERE/build/libs/fonts" "$new/fonts"
  fi
  local os_name native_dir
  os_name="$(uname -s 2>/dev/null || echo unknown)"
  case "$os_name" in
    Linux) native_dir="$HERE/libs/lwjgl-linux" ;;
    Darwin) native_dir="$HERE/libs/lwjgl-macos" ;;
    *) native_dir="" ;;
  esac
  if [ -n "$native_dir" ] && [ -d "$native_dir" ]; then
    mkdir -p "$new/natives"
    cp "$native_dir"/*.jar "$new/natives/" 2>/dev/null || true
    echo "[dist-unix] bundled OS natives from $native_dir"
  else
    echo "[dist-unix] note: optional $os_name GUI natives folder not found (checked libs/lwjgl-linux / libs/lwjgl-macos); headless CLI/MCP runs cleanly via RigFlow-headless.sh"
  fi
  if [ "${RIGFLOW_BUILD_AOT:-0}" = "1" ]; then
    echo "[dist-unix] RIGFLOW_BUILD_AOT=1: generating optional AOT cache"
    "$new/runtime/bin/java" -XX:+UseCompactObjectHeaders -XX:AOTCacheOutput="$new/rigflow.aot" \
      -jar "$new/rigflow-launcher.jar" --version || echo "[dist-unix] warning: AOT cache generation failed (continuing without rigflow.aot)"
  fi
  cat > "$new/RigFlow.sh" <<'EOF'
#!/usr/bin/env bash
set -euo pipefail
DIR="$(cd "$(dirname "$0")" && pwd)"
if [ -f "$DIR/rigflow.aot" ]; then
  exec "$DIR/runtime/bin/java" -XX:+UseCompactObjectHeaders "-XX:AOTCache=$DIR/rigflow.aot" -jar "$DIR/rigflow-launcher.jar" "$@"
else
  exec "$DIR/runtime/bin/java" -XX:+UseCompactObjectHeaders -jar "$DIR/rigflow-launcher.jar" "$@"
fi
EOF
  cat > "$new/RigFlow-headless.sh" <<'EOF'
#!/usr/bin/env bash
set -euo pipefail
DIR="$(cd "$(dirname "$0")" && pwd)"
if [ -f "$DIR/rigflow.aot" ]; then
  exec "$DIR/runtime/bin/java" -Djava.awt.headless=true -XX:+UseCompactObjectHeaders "-XX:AOTCache=$DIR/rigflow.aot" -jar "$DIR/rigflow-launcher.jar" "$@"
else
  exec "$DIR/runtime/bin/java" -Djava.awt.headless=true -XX:+UseCompactObjectHeaders -jar "$DIR/rigflow-launcher.jar" "$@"
fi
EOF
  chmod +x "$new/RigFlow.sh" "$new/RigFlow-headless.sh"
  rm -rf "$unix_dist"
  mv "$new" "$unix_dist"
  echo "[dist-unix] $unix_dist"
}

train_aot() {
  local java_bin
  java_bin="$(dirname "$JAVAC")/java"
  if [ ! -e "$java_bin" ] && [ ! -e "$java_bin.exe" ]; then
    java_bin="java"
  fi
  local aot_out="$HERE/build/libs/rigflow.aot"
  rm -f "$aot_out" "$aot_out.config"
  echo "[train-aot] generating optional JDK 25 AOT cache: $aot_out"
  "$java_bin" -XX:+UseCompactObjectHeaders -XX:AOTCacheOutput="$aot_out" -jar "$HERE/build/libs/rigflow-launcher.jar" --version
  rm -f "$aot_out.config"
  if [ ! -s "$aot_out" ]; then
    echo "[train-aot] ERROR: AOT cache was not generated at $aot_out"
    rc=1
    return
  fi
  echo "[train-aot] generated $aot_out ($(du -sh "$aot_out" | cut -f1))"
}

runtime_sdk() {
  local src_classes="$HERE/build/classes/app"
  if [ ! -d "$src_classes" ] && [ -d "$HERE/build/classes/main" ]; then
    src_classes="$HERE/build/classes/main"
  fi
  if [ ! -d "$src_classes" ]; then
    echo "[runtime-sdk] compiled classes directory missing; run ./build.sh app first"
    rc=1
    return
  fi
  mkdir -p "$HERE/build/libs" "$HERE/build/logs"
  local manifest="$HERE/build/logs/runtime-sdk-manifest.mf"
  printf '%s\n' \
    'Manifest-Version: 1.0' \
    'RigFlow-Runtime-Facade: org.rigflow.runtime.RigFlowRuntimeFacade' \
    '' > "$manifest"
  local out_jar="$HERE/build/libs/rigflow-runtime.jar"
  local stage="$HERE/build/classes/runtime-sdk"
  rm -rf "$stage" "$out_jar"
  mkdir -p "$stage"
  # Bundle pure Apache-2.0 libGDX core classes (gdx-*.jar, excluding backends/freetype) so
  # rigflow-runtime.jar is self-contained without pulling any GPL/LGPL modules.
  local gdx_core
  gdx_core=$(find "$LIBS/gdx" -maxdepth 1 -name 'gdx-[0-9]*.jar' ! -name '*-natives-*' ! -name '*backend*' ! -name '*freetype*' | sort | head -n 1 || true)
  if [ -n "$gdx_core" ] && [ -f "$gdx_core" ]; then
    (cd "$stage" && "$JAR" xf "$gdx_core")
    rm -rf "$stage/META-INF" "$stage/module-info.class"
  fi
  local pkg copied=0
  for pkg in \
    org/rigflow/runtime \
    org/rigflow/editor/model \
    org/rigflow/editor/runtime \
    org/rigflow/editor/live \
    org/rigflow/editor/nla \
    org/rigflow/editor/physics \
    org/rigflow/editor/puppet \
    org/rigflow/editor/deform \
    org/rigflow/editor/autorig \
    org/rigflow/editor/compositing \
    org/rigflow/editor/project/io; do
    if [ -d "$src_classes/$pkg" ]; then
      mkdir -p "$stage/$pkg"
      cp -r "$src_classes/$pkg/." "$stage/$pkg/"
      copied=$((copied + 1))
    fi
  done
  local extra_cls
  for extra_cls in \
    org/rigflow/editor/ui/tooltip/TooltipProvider.class \
    org/rigflow/editor/preview/PreviewAnimationState.class \
    org/rigflow/editor/properties/slot/SlotDarkColorSource.class \
    org/rigflow/editor/action/DeferredAction.class \
    'org/rigflow/editor/action/DeferredAction$1.class'; do
    if [ -f "$src_classes/$extra_cls" ]; then
      mkdir -p "$stage/$(dirname "$extra_cls")"
      cp "$src_classes/$extra_cls" "$stage/$extra_cls"
    fi
  done
  if [ "$copied" -eq 0 ]; then
    echo "[runtime-sdk] no runtime packages found in $src_classes"
    rc=1
    return
  fi
  "$JAR" cfm "$out_jar" "$manifest" -C "$stage" .
  echo "[runtime-sdk] jar: $out_jar"
}

case "$TARGET" in
  app) compile app ;;
  launcher) compile launcher ;;
  all) compile launcher; compile app ;;
  test) compile app; if [ "$rc" -eq 0 ]; then run_tests; fi ;;
  test-only) run_tests ;;
  gui-test) GUI_TESTS=1 run_tests ;;
  smoke) compile launcher; compile app; if [ "$rc" -eq 0 ]; then SMOKE_TESTS=1 run_tests; fi ;;
  dist) compile launcher; compile app; if [ "$rc" -eq 0 ]; then dist; fi ;;
  dist-smoke)
    compile launcher; compile app
    if [ "$rc" -eq 0 ]; then dist; fi
    if [ "$rc" -eq 0 ]; then
      SMOKE_TESTS=1 TEST_JAVA="$DIST_FOLDER/runtime/bin/java.exe" RIGFLOW_JARS="$DIST_FOLDER" RIGFLOW_DIST_SMOKE="$DIST_FOLDER" run_tests
    fi ;;
  dist-unix) compile launcher; compile app; if [ "$rc" -eq 0 ]; then dist_unix; fi ;;
  runtime-sdk) compile app; if [ "$rc" -eq 0 ]; then runtime_sdk; fi ;;
  train-aot) train_aot ;;
  regress) shift; regress "$@" ;;
  *) echo "Usage: $0 [app|launcher|all|test|test-only|gui-test|smoke|dist|dist-smoke|dist-unix|runtime-sdk|train-aot|regress]"; exit 2 ;;
esac

exit "$rc"
