package com.example.util

import kotlin.math.*

enum class SatelliteSource(val labelEn: String, val labelBn: String) {
    GOOGLE_HYBRID("Google Satellite (Hybrid)", "গুগল স্যাটেলাইট (হাইব্রিড)"),
    ESRI_IMAGERY("ESRI Aerial Photo", "ESRI স্যাটেলাইট ফটোগ্রাফি");

    fun getTileUrl(zoom: Int, tileX: Int, tileY: Int): String {
        return when (this) {
            GOOGLE_HYBRID -> "https://mt1.google.com/vt/lyrs=y&x=$tileX&y=$tileY&z=$zoom"
            ESRI_IMAGERY -> "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/$zoom/$tileY/$tileX"
        }
    }
}

data class TileInfo(
    val tileX: Int,
    val tileY: Int,
    val zoom: Int,
    val url: String,
    val screenX: Float,
    val screenY: Float,
    val sizePx: Float
)

object SatelliteTileHelper {

    fun latLonToWorld(lat: Double, lon: Double, zoom: Int): Pair<Double, Double> {
        val s = 256.0 * (1 shl zoom)
        val x = (lon + 180.0) / 360.0 * s
        val rad = Math.toRadians(lat.coerceIn(-85.05112878, 85.05112878))
        val y = (1.0 - ln(tan(rad) + 1.0 / cos(rad)) / Math.PI) / 2.0 * s
        return Pair(x, y)
    }

    fun worldToLatLon(x: Double, y: Double, zoom: Int): Pair<Double, Double> {
        val s = 256.0 * (1 shl zoom)
        val lon = x / s * 360.0 - 180.0
        val yNorm = 1.0 - 2.0 * y / s
        val lat = Math.toDegrees(atan(sinh(Math.PI * yNorm)))
        return Pair(lat, lon)
    }

    /**
     * Calculates the best Web Mercator zoom level for the given geographic span and canvas size.
     */
    fun computeOptimalZoom(
        minLat: Double, maxLat: Double,
        minLon: Double, maxLon: Double,
        viewWidthPx: Float, viewHeightPx: Float
    ): Int {
        val latSpan = max(0.0001, maxLat - minLat)
        val lonSpan = max(0.0001, maxLon - minLon)

        for (z in 19 downTo 14) {
            val s = 256.0 * (1 shl z)
            val pxWidth = (lonSpan / 360.0) * s
            val pxHeight = (latSpan / 180.0) * s // approx
            if (pxWidth <= viewWidthPx * 0.75f && pxHeight <= viewHeightPx * 0.75f) {
                return z.coerceIn(15, 19)
            }
        }
        return 18 // standard high-res parcel zoom
    }

    /**
     * Determines visible tiles covering the screen viewport for rendering.
     */
    fun getVisibleTiles(
        centerLat: Double,
        centerLon: Double,
        baseZoom: Int,
        scaleMultiplier: Float,
        panX: Float,
        panY: Float,
        viewWidthPx: Float,
        viewHeightPx: Float,
        source: SatelliteSource
    ): List<TileInfo> {
        val (centerX, centerY) = latLonToWorld(centerLat, centerLon, baseZoom)

        val halfW = viewWidthPx / 2f
        val halfH = viewHeightPx / 2f

        // Inverse screen bounds to world pixel coordinates
        val minWorldX = centerX + (-halfW - panX) / scaleMultiplier
        val maxWorldX = centerX + (halfW - panX) / scaleMultiplier
        val minWorldY = centerY + (-halfH - panY) / scaleMultiplier
        val maxWorldY = centerY + (halfH - panY) / scaleMultiplier

        val minTx = floor(minWorldX / 256.0).toInt()
        val maxTx = floor(maxWorldX / 256.0).toInt()
        val minTy = floor(minWorldY / 256.0).toInt()
        val maxTy = floor(maxWorldY / 256.0).toInt()

        val maxTilesCount = 1 shl baseZoom
        val tileSizeScreen = 256f * scaleMultiplier

        val tiles = mutableListOf<TileInfo>()

        // Safety clamp: don't load more than 36 tiles in a frame
        val clampedMinTx = max(0, minTx)
        val clampedMaxTx = min(maxTilesCount - 1, maxTx)
        val clampedMinTy = max(0, minTy)
        val clampedMaxTy = min(maxTilesCount - 1, maxTy)

        if ((clampedMaxTx - clampedMinTx + 1) * (clampedMaxTy - clampedMinTy + 1) > 40) {
            return emptyList()
        }

        for (tx in clampedMinTx..clampedMaxTx) {
            for (ty in clampedMinTy..clampedMaxTy) {
                val tileWorldX = tx * 256.0
                val tileWorldY = ty * 256.0

                val screenX = halfW + panX + ((tileWorldX - centerX) * scaleMultiplier).toFloat()
                val screenY = halfH + panY + ((tileWorldY - centerY) * scaleMultiplier).toFloat()

                tiles.add(
                    TileInfo(
                        tileX = tx,
                        tileY = ty,
                        zoom = baseZoom,
                        url = source.getTileUrl(baseZoom, tx, ty),
                        screenX = screenX,
                        screenY = screenY,
                        sizePx = tileSizeScreen
                    )
                )
            }
        }
        return tiles
    }
}
