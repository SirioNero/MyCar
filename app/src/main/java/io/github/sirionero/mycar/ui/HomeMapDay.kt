package io.github.sirionero.mycar.ui

import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.PropertyValue

/**
 * The colours of the Home's map in the light themes.
 *
 * OpenFreeMap's "positron" is all greys a shade apart: streets nearly the colour of the ground, grey
 * water, no green. As with the dark one ([HomeMapNight]) the style stays theirs, downloaded as it
 * is; once it has loaded, myCar gives its layers these colours, by their names: white streets on a
 * cool grey ground, blue water, green parks, names that don't shout. A layer the style no longer
 * has is skipped; one it gains keeps its own colours.
 */
internal object HomeMapDay {

    /** The land, and what the map shows before its first tiles arrive. */
    val LAND = 0xFFE6E8EB.toInt()

    private val BUILT = 0xFFEDEFF2.toInt()
    private val ICE = 0xFFF6F8FA.toInt()
    private val GREEN = 0xFFD3E6CF.toInt()
    private val WATER = 0xFFB9D3EC.toInt()
    private val BUILDING = 0xFFDADDE3.toInt()
    private val BUILDING_EDGE = 0xFFCFD3DA.toInt()
    private val ROAD_PATH = 0xFFF3F4F6.toInt()
    private val ROAD = 0xFFFFFFFF.toInt()
    private val ROAD_EDGE = 0xFFCBD0D8.toInt()
    private val ROAD_BIG_EDGE = 0xFFBDC3CD.toInt()
    private val TUNNEL = 0xFFF0F1F4.toInt()
    private val RAIL = 0xFFC5CAD3.toInt()
    private val BORDER = 0xFFA9B0BC.toInt()
    private val WORDS = 0xFF4B5260.toInt()
    private val WORDS_SMALL = 0xFF6B7280.toInt()
    private val WORDS_WATER = 0xFF4F78B0.toInt()
    private val HALO = 0xE6FFFFFF.toInt()

    /** Gives [style] its colours; how many of its layers took them. */
    fun paint(style: Style): Int {
        var painted = 0
        fun layer(id: String, vararg values: PropertyValue<*>) {
            val layer = style.getLayer(id) ?: return
            layer.setProperties(*values)
            painted++
        }
        fun fill(id: String, color: Int) = layer(id, PropertyFactory.fillColor(color))
        fun line(id: String, color: Int) = layer(id, PropertyFactory.lineColor(color))
        fun words(id: String, color: Int) =
            layer(id, PropertyFactory.textColor(color), PropertyFactory.textHaloColor(HALO), PropertyFactory.textHaloWidth(1.2f))

        layer("background", PropertyFactory.backgroundColor(LAND))
        fill("park", GREEN)
        fill("water", WATER)
        line("waterway", WATER)
        fill("landcover_ice_shelf", ICE)
        fill("landcover_glacier", ICE)
        fill("landuse_residential", BUILT)
        fill("landcover_wood", GREEN)
        HomeMapNight.grass(style, GREEN, above = "landcover_wood")
        layer("building", PropertyFactory.fillColor(BUILDING), PropertyFactory.fillOutlineColor(BUILDING_EDGE))

        line("aeroway-taxiway", ROAD_EDGE)
        line("aeroway-runway-casing", ROAD_EDGE)
        fill("aeroway-area", BUILT)
        line("aeroway-runway", ROAD)
        fill("road_area_pier", LAND)
        line("road_pier", LAND)

        // White streets on the grey ground; the main ones and the motorways with an edge that carries them.
        line("tunnel_motorway_casing", ROAD_EDGE)
        line("tunnel_motorway_inner", TUNNEL)
        line("highway_path", ROAD_PATH)
        line("highway_minor", ROAD)
        line("highway_major_casing", ROAD_EDGE)
        line("highway_major_inner", ROAD)
        line("highway_major_subtle", ROAD)
        line("highway_motorway_casing", ROAD_BIG_EDGE)
        line("highway_motorway_inner", ROAD)
        line("highway_motorway_subtle", ROAD)
        line("highway_motorway_bridge_casing", ROAD_BIG_EDGE)
        line("highway_motorway_bridge_inner", ROAD)

        for (rail in listOf("railway_transit", "railway_service", "railway")) {
            line(rail, RAIL)
            line("${rail}_dashline", BUILT)
        }

        line("boundary_3", BORDER)
        line("boundary_2", BORDER)
        line("boundary_disputed", BORDER)

        for (water in listOf("waterway_line_label", "water_name_point_label", "water_name_line_label")) words(water, WORDS_WATER)
        for (small in listOf("highway-name-path", "highway-name-minor", "highway-name-major", "airport", "label_other", "label_village")) {
            words(small, WORDS_SMALL)
        }
        for (big in listOf("label_town", "label_state", "label_city", "label_city_capital", "label_country_3", "label_country_2", "label_country_1")) {
            words(big, WORDS)
        }
        return painted
    }
}
