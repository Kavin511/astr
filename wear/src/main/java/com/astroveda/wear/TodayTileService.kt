package com.astroveda.wear

import android.content.Context
import androidx.concurrent.futures.CallbackToFutureAdapter
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DeviceParametersBuilders.DeviceParameters
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.DimensionBuilders.sp
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.LayoutElementBuilders.LayoutElement
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.time.Instant

/** Tile with the day score, its reason, the tithi and nakshatra in force and today's Rahu kaal. */
class TodayTileService : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> {
        val now = Instant.now()
        val today = WatchStore.read(this)
        val view = todayView(today, now)
        if (view == null) {
            val app = applicationContext
            scope.launch {
                if (today == null) WatchStore.pull(app)
                WatchStore.askPhone(app)
            }
        }
        val next = today?.nextChange(now)?.toEpochMilli() ?: (now.toEpochMilli() + HOUR)
        val tile = TileBuilders.Tile.Builder()
            .setResourcesVersion(RESOURCES)
            .setFreshnessIntervalMillis((next - now.toEpochMilli()).coerceIn(MINUTE, 6 * HOUR))
            .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(layout(this, requestParams.deviceConfiguration, view)))
            .build()
        return done(tile)
    }

    override fun onTileResourcesRequest(requestParams: RequestBuilders.ResourcesRequest): ListenableFuture<ResourceBuilders.Resources> =
        done(ResourceBuilders.Resources.Builder().setVersion(RESOURCES).build())

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun <T : Any> done(value: T): ListenableFuture<T> = CallbackToFutureAdapter.getFuture { it.set(value); "tile" }

    private companion object {
        const val RESOURCES = "1"
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE
    }
}

private const val GREY = 0xFFBDC1C6.toInt()
private const val WHITE = 0xFFFFFFFF.toInt()
private const val RED = 0xFFF28B82.toInt()

internal fun layout(context: Context, device: DeviceParameters, view: TodayView?): LayoutElement {
    val small = device.screenWidthDp < 210
    val side = device.screenWidthDp * if (small) 0.10f else 0.12f
    val body = if (small) 12f else 13f
    val column = LayoutElementBuilders.Column.Builder()
        .setWidth(expand())
        .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
    if (view == null) {
        column.addContent(text(context.getString(R.string.app_name), 14f, GREY, 1))
            .addContent(gap(6f))
            .addContent(text(context.getString(R.string.open_on_phone), 15f, WHITE, 3, bold = true))
    } else {
        val band = bandColor(view.band)
        val rahu = if (view.rahuKaalNow) RED else GREY
        column.addContent(
            LayoutElementBuilders.Row.Builder()
                .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                .addContent(text(view.score.toString(), if (small) 26f else 30f, band, 1, bold = true))
                .addContent(gap(6f, horizontal = true))
                .addContent(text(view.bandName, body + 1, band, 1, bold = true))
                .build(),
        )
        if (context.resources.configuration.fontScale <= 1.1f) column.addContent(text(view.why, body, WHITE, 2))
        column.addContent(gap(4f))
            .addContent(text("${view.rahuKaalLabel} ${view.rahuKaal}", body, rahu, 3, bold = view.rahuKaalNow))
            .addContent(text(view.tithi, body, WHITE, 2))
            .addContent(text(view.nakshatra, body, WHITE, 2))
    }
    val open = ModifiersBuilders.Clickable.Builder()
        .setId("open")
        .setOnClick(
            ActionBuilders.LaunchAction.Builder()
                .setAndroidActivity(
                    ActionBuilders.AndroidActivity.Builder()
                        .setPackageName(context.packageName)
                        .setClassName(MainActivity::class.java.name)
                        .build(),
                )
                .build(),
        )
        .build()
    return LayoutElementBuilders.Box.Builder()
        .setWidth(expand())
        .setHeight(expand())
        .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
        .setModifiers(
            ModifiersBuilders.Modifiers.Builder()
                .setClickable(open)
                .setPadding(ModifiersBuilders.Padding.Builder().setStart(dp(side)).setEnd(dp(side)).build())
                .build(),
        )
        .addContent(column.build())
        .build()
}

private fun text(value: String, size: Float, color: Int, maxLines: Int, bold: Boolean = false): LayoutElement =
    LayoutElementBuilders.Text.Builder()
        .setText(value)
        .setMaxLines(maxLines)
        .setOverflow(LayoutElementBuilders.TEXT_OVERFLOW_ELLIPSIZE_END)
        .setMultilineAlignment(LayoutElementBuilders.TEXT_ALIGN_CENTER)
        .setFontStyle(
            LayoutElementBuilders.FontStyle.Builder()
                .setSize(sp(size))
                .setColor(argb(color))
                .setWeight(if (bold) LayoutElementBuilders.FONT_WEIGHT_BOLD else LayoutElementBuilders.FONT_WEIGHT_NORMAL)
                .build(),
        )
        .build()

private fun gap(size: Float, horizontal: Boolean = false): LayoutElement =
    LayoutElementBuilders.Spacer.Builder().apply {
        if (horizontal) setWidth(dp(size)) else setHeight(dp(size))
    }.build()
