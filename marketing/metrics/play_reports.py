"""Play Console bulk reports (installs, ratings, acquisition, subscriptions) from its Cloud Storage bucket."""
import csv
import io
from datetime import date
from typing import Callable, Dict, Iterable, List, Optional

Fetch = Callable[[str], Optional[bytes]]
ListBlobs = Callable[[str], List[str]]


def decode(raw: bytes) -> List[Dict[str, str]]:
    text = raw.decode("utf-16") if raw[:2] in (b"\xff\xfe", b"\xfe\xff") else raw.decode("utf-8-sig")
    return [{k.strip(): (v or "").strip() for k, v in row.items() if k} for row in csv.DictReader(io.StringIO(text))]


def col(row: Dict[str, str], *names: str) -> str:
    lowered = {k.lower(): v for k, v in row.items()}
    for n in names:
        if n.lower() in lowered:
            return lowered[n.lower()]
    return ""


def num(s: str) -> float:
    s = s.replace(",", "").replace("%", "").strip()
    try:
        return float(s)
    except ValueError:
        return 0.0


def months(start: date, end: date) -> List[str]:
    out, y, m = [], start.year, start.month
    while (y, m) <= (end.year, end.month):
        out.append(f"{y}{m:02d}")
        y, m = (y + 1, 1) if m == 12 else (y, m + 1)
    return out


def rows_in(fetch: Fetch, paths: Iterable[str], start: date, end: date) -> List[Dict[str, str]]:
    rows = []
    for p in paths:
        raw = fetch(p)
        if raw:
            for r in decode(raw):
                d = col(r, "Date")
                if d and start.isoformat() <= d <= end.isoformat():
                    rows.append(r)
    return rows


def collect(fetch: Fetch, list_blobs: ListBlobs, pkg: str, start: date, end: date) -> dict:
    ms = months(start, end)
    out: dict = {}

    inst = rows_in(fetch, [f"stats/installs/installs_{pkg}_{m}_overview.csv" for m in ms], start, end)
    if inst:
        inst.sort(key=lambda r: col(r, "Date"))
        out["installs"] = {
            "days": len(inst),
            "last_day": col(inst[-1], "Date"),
            "user_installs": sum(num(col(r, "Daily User Installs")) for r in inst),
            "user_uninstalls": sum(num(col(r, "Daily User Uninstalls")) for r in inst),
            "active_devices": num(col(inst[-1], "Active Device Installs")),
        }

    rat = rows_in(fetch, [f"stats/ratings/ratings_{pkg}_{m}_overview.csv" for m in ms], start, end)
    if rat:
        rat.sort(key=lambda r: col(r, "Date"))
        out["rating"] = {"total_average": num(col(rat[-1], "Total Average Rating"))}

    acq = rows_in(
        fetch, [f"acquisition/retained_installers/retained_installers_{pkg}_{m}_channel.csv" for m in ms], start, end
    )
    if acq:
        channels: Dict[str, Dict[str, float]] = {}
        for r in acq:
            ch = channels.setdefault(col(r, "Acquisition Channel") or "Unknown", {"visitors": 0.0, "installers": 0.0})
            ch["visitors"] += num(col(r, "Store Listing Visitors"))
            ch["installers"] += num(col(r, "Installers"))
        out["acquisition"] = channels

    subs_paths = [
        p for p in list_blobs("financial-stats/subscriptions/") if pkg in p and any(f"_{m}_" in p for m in ms)
    ]
    subs = rows_in(fetch, subs_paths, start, end)
    if subs:
        subs.sort(key=lambda r: col(r, "Date"))
        last_day = col(subs[-1], "Date")
        out["subscriptions"] = {
            "new": sum(num(col(r, "New Subscriptions")) for r in subs),
            "cancelled": sum(num(col(r, "Cancelled Subscriptions")) for r in subs),
            "active": sum(num(col(r, "Active Subscriptions")) for r in subs if col(r, "Date") == last_day),
        }
    return out


def gcs_source(bucket_name: str):
    from google.cloud import storage

    bucket = storage.Client().bucket(bucket_name)

    def fetch(path: str) -> Optional[bytes]:
        blob = bucket.blob(path)
        return blob.download_as_bytes() if blob.exists() else None

    def list_blobs(prefix: str) -> List[str]:
        return [b.name for b in bucket.list_blobs(prefix=prefix)]

    return fetch, list_blobs


def dir_source(root: str):
    import os

    def fetch(path: str) -> Optional[bytes]:
        p = os.path.join(root, path)
        return open(p, "rb").read() if os.path.exists(p) else None

    def list_blobs(prefix: str) -> List[str]:
        base = os.path.join(root, prefix)
        if not os.path.isdir(base):
            return []
        return [os.path.join(prefix, f) for f in sorted(os.listdir(base))]

    return fetch, list_blobs
