#!/usr/bin/env python3
import concurrent.futures
import html
import json
import re
import sys
import time
import unicodedata
import urllib.error
import urllib.parse
import urllib.request
from collections import defaultdict
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
QURAN_TEXT_PATH = ROOT / "app/src/main/assets/qpc_hafs.json"
OUTPUT_DIR = ROOT / "app/src/main/assets/tajweed"
MANIFEST_PATH = ROOT / "app/src/main/assets/tajweed_manifest.json"
ENDPOINT = "https://quran-proxy.aliabuhassan1995-054.workers.dev/proxy-public/tajweed-verse"
TAG_REGEX = re.compile(r"<(/?)tajweed(?:\s+class\s*=\s*[\"']?([^\"'\s>]+)[\"']?)?\s*>", re.I)
TRAILING_VERSE_NUMBER_REGEX = re.compile(r"[\u00A0\s]*[٠-٩]+$")


def strip_trailing_verse_number(text: str) -> str:
    trimmed = TRAILING_VERSE_NUMBER_REGEX.sub("", text).strip()
    return trimmed or text.strip()


def is_combining(ch: str) -> bool:
    return unicodedata.category(ch) in {"Mn", "Mc", "Me"}


def build_clusters(text: str):
    clusters = []
    i = 0
    while i < len(text):
        start = i
        i += 1
        while i < len(text) and is_combining(text[i]):
            i += 1
        clusters.append((start, i, text[start:i]))
    return clusters


def normalize_cluster(text: str) -> str:
    cleaned = "".join(
        ch for ch in text
        if unicodedata.category(ch) not in {"Mn", "Mc", "Me"} and not (0x06D6 <= ord(ch) <= 0x06ED)
    )
    if cleaned in {"ء"}:
        return ""
    if text.startswith(("ى", "ٮ")) and "\u0670" in text:
        return ""

    out = []
    for ch in text:
        cp = ord(ch)
        cat = unicodedata.category(ch)
        if cat == "Cf":
            continue
        if ch.isspace() or ch == "\u00A0":
            continue
        if "\u0660" <= ch <= "\u0669":
            continue
        if ch == "\u0640":
            continue
        if ch == "\u0672":
            continue
        if 0x06D6 <= cp <= 0x06ED:
            continue
        if cat in {"Mn", "Mc", "Me"}:
            continue
        if ch == "ى":
            out.append("ي")
        else:
            out.append(ch)
    return "".join(out)


def parse_tajweed_markup(markup: str):
    annotations = []
    plain_parts = []
    stack = []
    cursor = 0

    for match in TAG_REGEX.finditer(markup):
        segment = markup[cursor:match.start()]
        plain_parts.append(re.sub(r"<[^>]+>", "", html.unescape(segment)).replace(">", ""))
        plain_text = "".join(plain_parts)

        is_closing = match.group(1) == "/"
        rule = match.group(2) or ""
        if is_closing:
            if stack and plain_text:
                open_rule, open_start = stack.pop()
                annotations.append(
                    {
                        "start": open_start,
                        "end": len(plain_text) - 1,
                        "rule": open_rule,
                    }
                )
        elif rule:
            stack.append((rule, len(plain_text)))

        cursor = match.end()

    plain_parts.append(re.sub(r"<[^>]+>", "", html.unescape(markup[cursor:])).replace(">", ""))
    plain_text = "".join(plain_parts)
    return plain_text, [item for item in annotations if item["start"] <= item["end"]]


def align_annotations(api_text: str, local_text: str, annotations):
    if not api_text or not local_text or not annotations:
        return []

    api_clusters = build_clusters(api_text)
    local_clusters = build_clusters(local_text)
    if not api_clusters or not local_clusters:
        return []

    api_filtered = [(i, normalize_cluster(cluster[2])) for i, cluster in enumerate(api_clusters)]
    api_filtered = [(i, token) for i, token in api_filtered if token]
    local_filtered = [(i, normalize_cluster(cluster[2])) for i, cluster in enumerate(local_clusters)]
    local_filtered = [(i, token) for i, token in local_filtered if token]

    if len(api_filtered) != len(local_filtered):
        return []
    if any(api_filtered[i][1] != local_filtered[i][1] for i in range(len(api_filtered))):
        return []

    api_filtered_indices = [index for index, _ in api_filtered]
    aligned = []

    for annotation in annotations:
        start_cluster = next(
            (idx for idx in range(len(api_clusters) - 1, -1, -1) if annotation["start"] in range(api_clusters[idx][0], api_clusters[idx][1])),
            None,
        )
        if start_cluster is None:
            continue
        end_cluster = next(
            (idx for idx in range(len(api_clusters) - 1, -1, -1) if annotation["end"] in range(api_clusters[idx][0], api_clusters[idx][1])),
            start_cluster,
        )

        try:
            start_filtered_index = api_filtered_indices.index(start_cluster)
        except ValueError:
            earlier = [i for i, value in enumerate(api_filtered_indices) if value < start_cluster]
            later = [i for i, value in enumerate(api_filtered_indices) if value > start_cluster]
            if earlier:
                start_filtered_index = earlier[-1]
            elif later:
                start_filtered_index = later[0]
            else:
                continue

        try:
            end_filtered_index = api_filtered_indices.index(end_cluster)
        except ValueError:
            earlier = [i for i, value in enumerate(api_filtered_indices) if value < end_cluster]
            end_filtered_index = earlier[-1] if earlier else start_filtered_index

        local_start_cluster = local_filtered[start_filtered_index][0]
        local_end_cluster = local_filtered[end_filtered_index][0]
        aligned.append(
            {
                "start": local_clusters[local_start_cluster][0],
                "end": local_clusters[local_end_cluster][1] - 1,
                "rule": annotation["rule"],
            }
        )

    return aligned


def fetch_markup(verse_key: str, retries: int = 4):
    url = f"{ENDPOINT}?{urllib.parse.urlencode({'verse_key': verse_key})}"
    for attempt in range(retries):
        try:
            request = urllib.request.Request(
                url,
                headers={
                    "Accept": "application/json",
                    "User-Agent": "Mozilla/5.0",
                },
            )
            with urllib.request.urlopen(request, timeout=30) as response:
                payload = json.loads(response.read().decode("utf-8"))
                return payload.get("verse", {}).get("text_uthmani_tajweed", "")
        except (urllib.error.URLError, urllib.error.HTTPError, TimeoutError, json.JSONDecodeError):
            if attempt == retries - 1:
                return ""
            time.sleep(0.6 * (attempt + 1))
    return ""


def process_verse(item):
    verse_key, local_text = item
    markup = fetch_markup(verse_key)
    if not markup:
        return verse_key, [], False
    plain_text, annotations = parse_tajweed_markup(markup)
    if not annotations:
        return verse_key, [], True
    aligned = align_annotations(plain_text, local_text, annotations)
    return verse_key, aligned, bool(aligned)


def main():
    with QURAN_TEXT_PATH.open("r", encoding="utf-8") as fh:
        quran = json.load(fh)

    all_verses = [
        (verse_key, strip_trailing_verse_number(payload["text"]))
        for verse_key, payload in sorted(
            quran.items(),
            key=lambda item: tuple(int(part) for part in item[0].split(":")),
        )
    ]

    OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
    by_surah = defaultdict(dict)
    existing_manifest = None
    if MANIFEST_PATH.exists():
        existing_manifest = json.loads(MANIFEST_PATH.read_text(encoding="utf-8"))
    for path in OUTPUT_DIR.glob("surah_*.json"):
        existing = json.loads(path.read_text(encoding="utf-8"))
        by_surah[str(existing["surah"])].update(existing.get("ayahs", {}))

    failed_only = {
        verse_key
        for verse_key in (existing_manifest or {}).get("failedVerses", [])
        if verse_key in quran
    }
    verses = [item for item in all_verses if item[0] in failed_only] if failed_only else all_verses
    failures = []

    with concurrent.futures.ThreadPoolExecutor(max_workers=16) as executor:
        for index, (verse_key, annotations, success) in enumerate(executor.map(process_verse, verses), start=1):
            surah_number = verse_key.split(":")[0]
            by_surah[surah_number][verse_key] = annotations
            if not success:
                failures.append(verse_key)
            if index % 250 == 0 or index == len(verses):
                print(f"{index}/{len(verses)} processed", flush=True)

    for surah_number, ayahs in by_surah.items():
        target = OUTPUT_DIR / f"surah_{surah_number}.json"
        target.write_text(
            json.dumps(
                {
                    "surah": int(surah_number),
                    "ayahs": ayahs,
                },
                ensure_ascii=False,
                separators=(",", ":"),
            ),
            encoding="utf-8",
        )

    all_failures = set(failures)
    if existing_manifest:
        all_failures.update(existing_manifest.get("failedVerses", []))
        all_failures.difference_update({verse_key for verse_key, _ in verses if verse_key not in failures})

    MANIFEST_PATH.write_text(
        json.dumps(
            {
                "version": 1,
                "totalVerses": len(all_verses),
                "surahCount": len(by_surah),
                "failedVerseCount": len(all_failures),
                "failedVerses": sorted(all_failures, key=lambda key: tuple(int(part) for part in key.split(":"))),
            },
            ensure_ascii=False,
            separators=(",", ":"),
        ),
        encoding="utf-8",
    )

    print(f"done. failed verses: {len(all_failures)}")
    return 0 if not all_failures else 1


if __name__ == "__main__":
    sys.exit(main())
