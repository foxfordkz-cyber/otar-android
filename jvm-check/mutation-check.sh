#!/usr/bin/env sh
# Мутационная проверка: убеждается, что HerdDatesTest ловит порчу production-кода.
#
# Копирует рабочее дерево во временный каталог, проверяет, что в копии тесты
# проходят, затем по очереди вносит мутации в КОПИЮ HerdDates.kt и ждёт, что
# тесты упадут именно на проверках (а не на компиляции или сети).
# Исходное рабочее дерево не изменяется: это проверяется по SHA-256.
#
# Запуск из корня репозитория: sh jvm-check/mutation-check.sh
set -eu

ROOT=$(cd "$(dirname "$0")/.." && pwd)
REL=app/src/main/java/kz/otar/HerdDates.kt
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT

sha() { if command -v sha256sum >/dev/null 2>&1; then sha256sum "$1"; else shasum -a 256 "$1"; fi | cut -d' ' -f1; }
ORIG_SHA=$(sha "$ROOT/$REL")

# Копия отслеживаемых и новых (не игнорируемых) файлов, без build-каталогов.
mkdir "$TMP/repo"
(cd "$ROOT" && git ls-files -z --cached --others --exclude-standard | tar --null -T - -cf -) \
    | (cd "$TMP/repo" && tar -xf -)
COPY="$TMP/repo/$REL"
cp "$COPY" "$TMP/HerdDates.kt.orig"

run_tests() { # $1 — имя лога
    sh "$ROOT/gradlew" -p "$TMP/repo/jvm-check" test --console=plain >"$TMP/$1.log" 2>&1
}

echo "== базовый прогон в копии (должен пройти)"
if ! run_tests base; then
    tail -40 "$TMP/base.log"
    echo "ОШИБКА: тесты не проходят на немутированной копии" >&2
    exit 2
fi

FAILED=0
N=0
mutate() { # $1 — описание, $2 — исходная строка, $3 — замена (литералы, без regex)
    cp "$TMP/HerdDates.kt.orig" "$COPY"
    python3 -I - "$COPY" "$2" "$3" <<'PY'
import sys
path, old, new = sys.argv[1], sys.argv[2], sys.argv[3]
data = open(path, encoding="utf-8", newline="").read()
if data.count(old) != 1:
    sys.exit(f"мутация не применима: {old!r} встречается {data.count(old)} раз")
open(path, "w", encoding="utf-8", newline="").write(data.replace(old, new))
PY
    N=$((N + 1))
    LOG="$TMP/m$N.log"
    echo "== мутация: $1"
    if run_tests "m$N"; then
        echo "   НЕ ПОЙМАНА: тесты прошли с испорченным кодом" >&2
        FAILED=$((FAILED + 1))
    elif grep -q "FAILED" "$LOG" && grep -q "tests completed" "$LOG"; then
        grep "tests completed" "$LOG" | sed 's/^/   поймана: /'
    else
        tail -30 "$LOG"
        echo "   сборка упала не на тестах (сеть/компиляция?), результат не засчитан" >&2
        FAILED=$((FAILED + 1))
    fi
}

mutate "срок стельности коровы 285 -> 280" '"cow"   -> 285' '"cow"   -> 280'
mutate "dateFromBirth сдвигает на день больше" \
    'cal.add(Calendar.DAY_OF_YEAR, offsetDays)' 'cal.add(Calendar.DAY_OF_YEAR, offsetDays + 1)'
mutate "месяц без поправки -1 в calcExpectedBirth" \
    'cal.set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())' \
    'cal.set(parts[0].toInt(), parts[1].toInt(), parts[2].toInt())'

if [ "$(sha "$ROOT/$REL")" != "$ORIG_SHA" ]; then
    echo "ОШИБКА: исходный $REL изменился" >&2
    exit 3
fi
echo "== исходный $REL не изменён (sha256 $ORIG_SHA)"

if [ "$FAILED" -ne 0 ]; then
    echo "ИТОГ: $FAILED мутаций не поймано" >&2
    exit 1
fi
echo "ИТОГ: все мутации пойманы"
