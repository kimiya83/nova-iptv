package com.example.iptv.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.iptv.ui.theme.TvPalette

@Composable
fun HomeScreen(
    liveCount: Int,
    moviesCount: Int,
    seriesCount: Int,
    sportsCount: Int,
    totalItemsCount: Int,
    onToggleLanguage: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenChannels: () -> Unit,
    onOpenMovies: () -> Unit,
    onOpenSeries: () -> Unit,
    onOpenSports: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenHistory: () -> Unit
) {
    val sections = listOf(
        Quad("LIVE", "Live TV", liveCount, onOpenChannels),
        Quad("CINEMA", "Movies", moviesCount, onOpenMovies),
        Quad("SERIES", "TV Series", seriesCount, onOpenSeries),
        Quad("SPORTS", "Sports", sportsCount, onOpenSports)
    )
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 36.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Surface(color = TvPalette.FocusAccent, shape = RoundedCornerShape(12.dp)) {
                Text(
                    "NOVA",
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    color = Color.Black,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("NOVA IPTV", color = TvPalette.TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text("$totalItemsCount items in library", color = TvPalette.TextSecondary, fontSize = 13.sp)
            }
            OutlinedButton(onClick = onToggleLanguage) { Text("FA / EN") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = onOpenPlaylists) { Text("Playlists") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = onOpenSettings) { Text("Settings") }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onOpenSearch) { Text("Search") }
            OutlinedButton(onClick = onOpenHistory) { Text("History") }
        }

        Text("EXPLORE", color = TvPalette.FocusAccent, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(sections) { section ->
                HomeCard(
                    title = section.title,
                    subtitle = section.subtitle,
                    count = section.count,
                    onClick = section.onClick
                )
            }
        }

        Text("D-Pad to move  •  OK to open  •  Search / History above", color = TvPalette.TextSecondary, fontSize = 12.sp)
    }
}

private data class Quad(val title: String, val subtitle: String, val count: Int, val onClick: () -> Unit)

@Composable
private fun HomeCard(title: String, subtitle: String, count: Int, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(2.dp, TvPalette.BorderIdle),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = TvPalette.Surface),
        modifier = Modifier.fillMaxWidth().height(120.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(title, color = TvPalette.FocusAccent, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            Text(subtitle, color = TvPalette.TextPrimary)
            Text("$count items", color = TvPalette.TextSecondary, fontSize = 12.sp)
        }
    }
}
