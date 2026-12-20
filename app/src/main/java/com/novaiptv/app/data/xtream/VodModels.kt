package com.novaiptv.app.data.xtream

data class VodCategory(val id: String, val name: String)

data class Movie(
    val id: String,
    val name: String,
    val poster: String = "",
    val rating: String = "",
    val ext: String = "mp4",
    val categoryId: String = ""
)

/** جزئیات فیلم (از get_vod_info)؛ همه فیلدها ممکن است خالی باشند. */
data class MovieInfo(
    val plot: String = "",
    val genre: String = "",
    val year: String = "",
    val duration: String = "",
    val cast: String = "",
    val director: String = "",
    val poster: String = ""
)

data class Series(
    val id: String,
    val name: String,
    val cover: String = "",
    val plot: String = "",
    val genre: String = "",
    val rating: String = "",
    val year: String = "",
    val categoryId: String = ""
)

data class Episode(
    val id: String,
    val season: Int,
    val number: Int,
    val title: String,
    val ext: String = "mp4",
    val plot: String = "",
    val duration: String = "",
    val image: String = ""
)

data class SeriesDetail(
    val series: Series,
    val seasons: List<Int>,
    val episodes: List<Episode>
) {
    fun episodesOf(season: Int): List<Episode> = episodes.filter { it.season == season }
}

/** یک مورد قابل پخش در پلیر فیلم/سریال. [progressKey] برای ذخیرهٔ ادامهٔ پخش است. */
data class VodPlayItem(
    val title: String,
    val subtitle: String,
    val url: String,
    val progressKey: String
)
