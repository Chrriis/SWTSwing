#!/usr/bin/env bash
# Builds SWTSwing if necessary and installs it into an Eclipse installation (Linux, GTK).
#
# Usage: ./install.sh <eclipse-directory>
#
# Run it as your normal user: Maven must not run as root. The script calls sudo itself
# if the Eclipse directory is not writable. Maven options can be set in MAVEN_ARGS.
#
#  0. runs Maven if a bundle is missing or older than its sources
#  1. keeps the original SWT plug-in in <eclipse-directory>/
#  2. replaces it in plugins/ with the SWTSwing fragment
#  3. replaces the SWTSwing preferences plug-in in dropins/
#  4. runs "eclipse -clean -initialize"
set -euo pipefail

die() { echo "Error: $*" >&2; exit 1; }

[ $# -eq 1 ] || die "usage: $0 <eclipse-directory>"
repo=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
eclipse=$(realpath -e -- "$1") || die "no such directory: $1"

[ -x "$eclipse/eclipse" ] && [ -d "$eclipse/plugins" ] || die "not an Eclipse installation: $eclipse"

# Launcher and bundled JRE are both located in the installation.
for process in /proc/[0-9]*; do
	case "$(readlink "$process/exe" 2>/dev/null || true)" in
	"$eclipse"/*) die "Eclipse is running (process ${process#/proc/}), close it first" ;;
	esac
done

shopt -s nullglob
installed=("$eclipse"/plugins/org.eclipse.swt.gtk.linux.x86_64_*.jar)
[ ${#installed[@]} -eq 1 ] || die "expected one GTK SWT plug-in in $eclipse/plugins, found ${#installed[@]}"
name=$(basename "${installed[0]}")

# The org.eclipse.swt host requires its fragment in exactly this version.
fragment="$repo/SWTSwing/target/replacement/$name"

find_preferences() {
	# The time stamp in the file name sorts the newest build last.
	local built=("$repo"/SWTSwingPreferences/target/org.eclipse.swt.swing.preferences_*.jar)
	preferences=
	[ ${#built[@]} -eq 0 ] || preferences=${built[-1]}
}

is_outdated() {
	[ -n "$(find "$repo/pom.xml" "$repo/SWTSwing" "$repo/SWTSwingPreferences" \
		\( -name target -o -name bin -o -name '.?*' \) -prune -o \
		-type f ! -name '*.jar' -newer "$1" -print -quit)" ]
}

find_preferences
if [ ! -f "$fragment" ] || [ -z "$preferences" ] || is_outdated "$fragment" || is_outdated "$preferences"; then
	[ "$EUID" -ne 0 ] || die "SWTSwing must be built first. Run this script without sudo, it asks for the password itself"
	command -v mvn >/dev/null || die "SWTSwing must be built first, but mvn was not found"
	echo "Building SWTSwing ..."
	# An incremental compilation of single files resolves SWT classes against the native fragment.
	rm -rf -- "$repo/SWTSwing/target/classes"
	version=${name#org.eclipse.swt.gtk.linux.x86_64_}
	(cd "$repo" && mvn -q -pl SWTSwing,SWTSwingPreferences -am -DskipTests \
		-Dswt.replacement.version="${version%.jar}" package) || die "the Maven build failed"
	find_preferences
	[ -f "$fragment" ] && [ -n "$preferences" ] || die "the Maven build did not create the expected bundles"
else
	echo "The SWTSwing build is up to date"
fi

is_swtswing() {
	[ -n "$(unzip -Z1 "$1" 'org/eclipse/swt/internal/swing/*' 2>/dev/null)" ]
}
command -v unzip >/dev/null || die "unzip is required"
is_swtswing "$fragment" || die "$fragment is not an SWTSwing build"

if ! { [ -w "$eclipse" ] && [ -w "$eclipse/plugins" ]; }; then
	[ "$EUID" -ne 0 ] || die "$eclipse is not writable"
	echo "$eclipse is not writable, continuing with sudo"
	exec sudo -- "$(realpath -- "${BASH_SOURCE[0]}")" "$eclipse"
fi

backup="$eclipse/$name"
if is_swtswing "${installed[0]}"; then
	if [ -f "$backup" ]; then
		echo "SWTSwing is already installed, keeping the backup $backup"
	else
		echo "Warning: SWTSwing is already installed and there is no backup of the original plug-in" >&2
	fi
else
	cp -p -- "${installed[0]}" "$backup"
	echo "Original plug-in saved as $backup"
fi

install -m 644 -- "$fragment" "$eclipse/plugins/$name"
echo "Installed plugins/$name"

mkdir -p "$eclipse/dropins"
rm -f -- "$eclipse"/dropins/org.eclipse.swt.swing.preferences[-_]*.jar
install -m 644 -- "$preferences" "$eclipse/dropins/"
echo "Installed dropins/$(basename "$preferences")"

echo "Running eclipse -clean -initialize ..."
if ! output=$("$eclipse/eclipse" -nosplash --launcher.suppressErrors -clean -initialize \
	-configuration "$eclipse/configuration" 2>&1); then
	echo "$output" >&2
	die "eclipse -clean -initialize failed"
fi

echo "Done. Start Eclipse once as your normal user with: $eclipse/eclipse -clean"
