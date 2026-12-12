"""Funnel counts from the Firebase-linked GA4 property (only users who consented to analytics are counted)."""
from datetime import date

FUNNEL = [
    "onboarding_complete",
    "today_view",
    "reveal_view",
    "reveal_share",
    "reading_open",
    "paywall_view",
    "planner_paywall_view",
    "plan_select",
    "purchase_result",
    "pdf_export",
    "share_card",
    "ask_open",
]


def collect(property_id: str, start: date, end: date, stream_id: str = "") -> dict:
    from google.analytics.data_v1beta import BetaAnalyticsDataClient
    from google.analytics.data_v1beta.types import (
        DateRange, Dimension, Filter, FilterExpression, Metric, RunReportRequest,
    )

    client = BetaAnalyticsDataClient()
    rng = [DateRange(start_date=start.isoformat(), end_date=end.isoformat())]
    prop = f"properties/{property_id}"
    only = (
        FilterExpression(filter=Filter(field_name="streamId", string_filter=Filter.StringFilter(value=stream_id)))
        if stream_id
        else None
    )

    users = client.run_report(
        RunReportRequest(property=prop, date_ranges=rng, metrics=[Metric(name="activeUsers"), Metric(name="newUsers")],
                         dimension_filter=only)
    )
    active, new = (int(v.value) for v in users.rows[0].metric_values) if users.rows else (0, 0)

    ev = client.run_report(
        RunReportRequest(
            property=prop,
            date_ranges=rng,
            dimensions=[Dimension(name="eventName")],
            metrics=[Metric(name="eventCount"), Metric(name="totalUsers")],
            dimension_filter=only,
        )
    )
    events = {
        r.dimension_values[0].value: {"count": int(r.metric_values[0].value), "users": int(r.metric_values[1].value)}
        for r in ev.rows
        if r.dimension_values[0].value in FUNNEL
    }
    return {"active_users": active, "new_users": new, "events": events}
