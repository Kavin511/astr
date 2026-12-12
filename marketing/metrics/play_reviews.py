"""Reviews from the Play Developer API (it returns only the last 7 days, which matches a weekly report)."""
from typing import List


def collect(pkg: str) -> List[dict]:
    from googleapiclient.discovery import build

    api = build("androidpublisher", "v3", cache_discovery=False)
    reviews, token = [], None
    while True:
        resp = api.reviews().list(packageName=pkg, token=token, maxResults=100).execute()
        for r in resp.get("reviews", []):
            c = (r.get("comments") or [{}])[0].get("userComment", {})
            reviews.append(
                {
                    "id": r.get("reviewId"),
                    "stars": c.get("starRating"),
                    "text": (c.get("text") or "").strip(),
                    "lang": c.get("reviewerLanguage"),
                    "version": c.get("appVersionName"),
                    "replied": any("developerComment" in x for x in r.get("comments", [])),
                }
            )
        token = (resp.get("tokenPagination") or {}).get("nextPageToken")
        if not token:
            return reviews
