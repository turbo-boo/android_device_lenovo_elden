#!/bin/bash
#
# SPDX-FileCopyrightText: The LineageOS Project
# SPDX-License-Identifier: Apache-2.0
#
# Apply patches/<project>/*.patch to the source tree. Patches that are already
# applied are skipped, so this can be re-run after every repo sync.
#
# Usage: device/lenovo/elden/patches/apply.sh [source tree root]

PATCHES="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
TOP="${1:-$(cd "$PATCHES/../../../.." && pwd)}"

failed=0
for dir in "$PATCHES"/*/; do
    name=$(basename "$dir")
    path=${name#platform_}
    path=${path//_//}
    [ -d "$TOP/$path" ] || [ ! -d "$TOP/hardware/$path" ] || path=hardware/$path
    repo="$TOP/$path"

    if ! git -C "$repo" rev-parse --git-dir >/dev/null 2>&1; then
        echo "skip     $path (not checked out)"
        continue
    fi

    # Commits on top of the manifest revision.
    base=$(git -C "$repo" for-each-ref --count=1 --format='%(refname)' refs/remotes/m)
    if [ -n "$base" ]; then
        range=("$base..HEAD")
    else
        range=(-n 100 HEAD)
    fi

    for patch in "$dir"*.patch; do
        file=$(basename "$patch")
        subject=$(git mailinfo /dev/null /dev/null <"$patch" | sed -n 's/^Subject: //p')
        if git -C "$repo" log --format=%s "${range[@]}" | grep -Fxq -- "$subject" ||
                git -C "$repo" apply --check --reverse "$patch" 2>/dev/null; then
            echo "present  $path: $file"
        elif git -C "$repo" am -3 -q "$patch"; then
            echo "applied  $path: $file"
        else
            git -C "$repo" am --abort
            echo "FAILED   $path: $file"
            failed=1
            break
        fi
    done
done

exit $failed
