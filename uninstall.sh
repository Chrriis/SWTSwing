#!/usr/bin/env bash
# Removes SWTSwing from an Eclipse installation and restores the original SWT plug-in
# that install.sh saved (Linux, GTK).
#
# Usage: ./uninstall.sh <eclipse-directory>
#
# The script calls sudo itself if the Eclipse directory is not writable.
#
#  1. restores the original SWT plug-in in plugins/; the saved copy is kept
#  2. removes the SWTSwing preferences plug-in from dropins/
#  3. runs "eclipse -clean -initialize"
set -euo pipefail

die() { echo "Error: $*" >&2; exit 1; }

[ $# -eq 1 ] || die "usage: $0 <eclipse-directory>"
eclipse=$(realpath -e -- "$1") || die "no such directory: $1"

[ -x "$eclipse/eclipse" ] && [ -d "$eclipse/plugins" ] || die "not an Eclipse installation: $eclipse"
command -v unzip >/dev/null || die "unzip is required"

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
backup="$eclipse/$name"

is_swtswing() {
	[ -n "$(unzip -Z1 "$1" 'org/eclipse/swt/internal/swing/*' 2>/dev/null)" ]
}

if ! { [ -w "$eclipse" ] && [ -w "$eclipse/plugins" ]; }; then
	[ "$EUID" -ne 0 ] || die "$eclipse is not writable"
	echo "$eclipse is not writable, continuing with sudo"
	exec sudo -- "$(realpath -- "${BASH_SOURCE[0]}")" "$eclipse"
fi

if is_swtswing "${installed[0]}"; then
	[ -f "$backup" ] || die "the saved original plug-in is missing: $backup"
	unzip -tq "$backup" >/dev/null 2>&1 || die "the saved plug-in is damaged: $backup"
	! is_swtswing "$backup" || die "the saved plug-in is an SWTSwing build, not the original: $backup"
	install -m 644 -- "$backup" "$eclipse/plugins/$name"
	echo "Restored plugins/$name (saved copy kept in $eclipse)"
else
	echo "The original SWT plug-in is already installed"
fi

for preferences in "$eclipse"/dropins/org.eclipse.swt.swing.preferences[-_]*.jar; do
	rm -f -- "$preferences"
	echo "Removed dropins/$(basename "$preferences")"
done

echo "Running eclipse -clean -initialize ..."
if ! output=$("$eclipse/eclipse" -nosplash --launcher.suppressErrors -clean -initialize \
	-configuration "$eclipse/configuration" 2>&1); then
	echo "$output" >&2
	die "eclipse -clean -initialize failed"
fi

echo "Done. Start Eclipse once as your normal user with: $eclipse/eclipse -clean"
