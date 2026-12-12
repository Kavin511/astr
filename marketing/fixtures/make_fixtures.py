"""Writes made-up sample reports (UTF-16, like Play's) so the pipeline can be run without Google access."""
import json, random
from datetime import date, timedelta
from pathlib import Path

PKG = "com.devstudioworks.pushya"
root = Path(__file__).parent / "sample"
random.seed(7)
days = [date(2026, 11, 23) + timedelta(days=i) for i in range(21)]


def write(path, header, rows):
    p = root / path
    p.parent.mkdir(parents=True, exist_ok=True)
    lines = [",".join(header)] + [",".join(str(c) for c in r) for r in rows]
    p.write_bytes(("\n".join(lines) + "\n").encode("utf-16"))


for m in sorted({d.strftime("%Y%m") for d in days}):
    md = [d for d in days if d.strftime("%Y%m") == m]
    write(f"stats/installs/installs_{PKG}_{m}_overview.csv",
          ["Date", "Package Name", "Daily Device Installs", "Daily Device Uninstalls", "Daily User Installs",
           "Daily User Uninstalls", "Active Device Installs"],
          [[d, PKG, n := random.randint(3, 15), u := random.randint(0, 5), n, u, 300 + i * 4] for i, d in enumerate(md)])
    write(f"stats/ratings/ratings_{PKG}_{m}_overview.csv",
          ["Date", "Package Name", "Daily Average Rating", "Total Average Rating"],
          [[d, PKG, "NA", round(4.1 + random.random() / 5, 2)] for d in md])
    write(f"acquisition/retained_installers/retained_installers_{PKG}_{m}_channel.csv",
          ["Date", "Package Name", "Acquisition Channel", "Store Listing Visitors", "Installers"],
          [[d, PKG, ch, v := random.randint(10, 60), random.randint(1, v // 3)]
           for d in md for ch in ("Google Play search", "Google Play explore", "Third-party referrers")])
    write(f"financial-stats/subscriptions/subscriptions_{PKG}_pushya_premium_{m}_country.csv",
          ["Date", "Package Name", "Product ID", "Country", "New Subscriptions", "Cancelled Subscriptions",
           "Active Subscriptions"],
          [[d, PKG, "pushya_premium", "IN", random.randint(0, 2), random.randint(0, 1), 12 + i // 3]
           for i, d in enumerate(md)])

(root / "reviews.json").write_text(json.dumps([
    {"id": "r1", "stars": 5, "text": "Sample: timeline is accurate", "lang": "en", "version": "1.2.1", "replied": True},
    {"id": "r2", "stars": 2, "text": "Sample: place search slow", "lang": "en", "version": "1.2.1", "replied": False},
], indent=2))
(root / "ga4.json").write_text(json.dumps({"active_users": 210, "new_users": 64, "events": {
    "onboarding_complete": {"count": 51, "users": 51}, "paywall_view": {"count": 90, "users": 40},
    "purchase_result": {"count": 4, "users": 3}, "reveal_share": {"count": 6, "users": 5}}}, indent=2))
print(root)
