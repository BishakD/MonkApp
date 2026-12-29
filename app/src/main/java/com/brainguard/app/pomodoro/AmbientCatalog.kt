package com.brainguard.app.pomodoro

import androidx.annotation.RawRes
import androidx.compose.runtime.Immutable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AirportShuttle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Cabin
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Church
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.CrueltyFree
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DirectionsBoat
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.DirectionsSubway
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.EmojiNature
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.FlutterDash
import androidx.compose.material.icons.rounded.Forest
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocalLaundryService
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Sailing
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.ScubaDiving
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.SportsBar
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.TempleBuddhist
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.Toys
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.VideoCameraBack
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.Window
import androidx.compose.material.icons.rounded.WindPower
import androidx.compose.ui.graphics.vector.ImageVector
import com.brainguard.app.R

@Immutable
data class AmbientSoundItem(
    val id: String,
    val label: String,
    val categoryId: String,
    val categoryTitle: String,
    val relativePath: String,
    val icon: ImageVector,
    @RawRes val bundledRawRes: Int? = null,
    val searchKey: String = "${label.lowercase(java.util.Locale.ROOT)}\n${categoryTitle.lowercase(java.util.Locale.ROOT)}"
) {
    val fileExtension: String
        get() = relativePath.substringAfterLast('.', "mp3")

    // Pinned to verified upstream remvze/moodist commit (main as of 2026-12-28) for immutable audio URLs
    val candidateUrls: List<String>
        get() = listOf(
            "https://cdn.jsdelivr.net/gh/remvze/moodist@${AmbientCatalog.MOODIST_COMMIT}/public/$relativePath",
            "https://raw.githubusercontent.com/remvze/moodist/${AmbientCatalog.MOODIST_COMMIT}/public/$relativePath"
        )
}

@Immutable
data class AmbientSoundCategory(
    val id: String,
    val title: String,
    val icon: ImageVector,
    val sounds: List<AmbientSoundItem>
)

/**
 * Complete 84-sound catalog sourced directly from https://github.com/remvze/moodist (MIT).
 * 5 starter-mix tracks are bundled offline in res/raw, white/pink/brown noise are synthesized
 * offline via [ProceduralNoisePlayer], and the remaining 76 tracks stream and cache in
 * cacheDir/ambient_cache on first tap.
 */
object AmbientCatalog {
    /** Pinned upstream remvze/moodist commit SHA (main as of 2026-12-28). */
    const val MOODIST_COMMIT = "11c0be2200116a3635880d600fd6953899cc51a3"

    val categories: List<AmbientSoundCategory> = listOf(
        AmbientSoundCategory(
            id = "nature",
            title = "Nature",
            icon = Icons.Rounded.Park,
            sounds = listOf(
                AmbientSoundItem("river", "River", "nature", "Nature", "sounds/nature/river.mp3", Icons.Rounded.Water),
                AmbientSoundItem("waves", "Waves", "nature", "Nature", "sounds/nature/waves.mp3", Icons.Rounded.Waves, R.raw.moodist_waves),
                AmbientSoundItem("campfire", "Campfire", "nature", "Nature", "sounds/nature/campfire.mp3", Icons.Rounded.LocalFireDepartment, R.raw.moodist_campfire),
                AmbientSoundItem("wind", "Wind", "nature", "Nature", "sounds/nature/wind.mp3", Icons.Rounded.Air),
                AmbientSoundItem("howling-wind", "Howling Wind", "nature", "Nature", "sounds/nature/howling-wind.mp3", Icons.Rounded.Air),
                AmbientSoundItem("wind-in-trees", "Wind in Trees", "nature", "Nature", "sounds/nature/wind-in-trees.mp3", Icons.Rounded.Park),
                AmbientSoundItem("waterfall", "Waterfall", "nature", "Nature", "sounds/nature/waterfall.mp3", Icons.Rounded.Water),
                AmbientSoundItem("walk-in-snow", "Walk in Snow", "nature", "Nature", "sounds/nature/walk-in-snow.mp3", Icons.Rounded.AcUnit),
                AmbientSoundItem("walk-on-leaves", "Walk on Leaves", "nature", "Nature", "sounds/nature/walk-on-leaves.mp3", Icons.Rounded.Eco),
                AmbientSoundItem("walk-on-gravel", "Walk on Gravel", "nature", "Nature", "sounds/nature/walk-on-gravel.mp3", Icons.Rounded.Grain),
                AmbientSoundItem("droplets", "Droplets", "nature", "Nature", "sounds/nature/droplets.mp3", Icons.Rounded.WaterDrop),
                AmbientSoundItem("jungle", "Jungle", "nature", "Nature", "sounds/nature/jungle.mp3", Icons.Rounded.Forest)
            )
        ),
        AmbientSoundCategory(
            id = "rain",
            title = "Rain",
            icon = Icons.Rounded.Thunderstorm,
            sounds = listOf(
                AmbientSoundItem("light-rain", "Light Rain", "rain", "Rain", "sounds/rain/light-rain.mp3", Icons.Rounded.WaterDrop, R.raw.moodist_light_rain),
                AmbientSoundItem("heavy-rain", "Heavy Rain", "rain", "Rain", "sounds/rain/heavy-rain.mp3", Icons.Rounded.Thunderstorm),
                AmbientSoundItem("thunder", "Thunder", "rain", "Rain", "sounds/rain/thunder.mp3", Icons.Rounded.Bolt),
                AmbientSoundItem("rain-on-window", "Rain on Window", "rain", "Rain", "sounds/rain/rain-on-window.mp3", Icons.Rounded.Window, R.raw.moodist_rain_on_window),
                AmbientSoundItem("rain-on-car-roof", "Rain on Car Roof", "rain", "Rain", "sounds/rain/rain-on-car-roof.mp3", Icons.Rounded.DirectionsCar),
                AmbientSoundItem("rain-on-umbrella", "Rain on Umbrella", "rain", "Rain", "sounds/rain/rain-on-umbrella.mp3", Icons.Rounded.BeachAccess),
                AmbientSoundItem("rain-on-tent", "Rain on Tent", "rain", "Rain", "sounds/rain/rain-on-tent.mp3", Icons.Rounded.Cabin),
                AmbientSoundItem("rain-on-leaves", "Rain on Leaves", "rain", "Rain", "sounds/rain/rain-on-leaves.mp3", Icons.Rounded.Eco)
            )
        ),
        AmbientSoundCategory(
            id = "animals",
            title = "Animals",
            icon = Icons.Rounded.Pets,
            sounds = listOf(
                AmbientSoundItem("birds", "Birds", "animals", "Animals", "sounds/animals/birds.mp3", Icons.Rounded.FlutterDash),
                AmbientSoundItem("seagulls", "Seagulls", "animals", "Animals", "sounds/animals/seagulls.mp3", Icons.Rounded.FlutterDash),
                AmbientSoundItem("crickets", "Crickets", "animals", "Animals", "sounds/animals/crickets.mp3", Icons.Rounded.EmojiNature),
                AmbientSoundItem("wolf", "Wolf", "animals", "Animals", "sounds/animals/wolf.mp3", Icons.Rounded.Pets),
                AmbientSoundItem("owl", "Owl", "animals", "Animals", "sounds/animals/owl.mp3", Icons.Rounded.Bedtime),
                AmbientSoundItem("frog", "Frog", "animals", "Animals", "sounds/animals/frog.mp3", Icons.Rounded.EmojiNature),
                AmbientSoundItem("dog-barking", "Dog Barking", "animals", "Animals", "sounds/animals/dog-barking.mp3", Icons.Rounded.Pets),
                AmbientSoundItem("horse-gallop", "Horse Gallop", "animals", "Animals", "sounds/animals/horse-gallop.mp3", Icons.Rounded.CrueltyFree),
                AmbientSoundItem("cat-purring", "Cat Purring", "animals", "Animals", "sounds/animals/cat-purring.mp3", Icons.Rounded.Pets),
                AmbientSoundItem("crows", "Crows", "animals", "Animals", "sounds/animals/crows.mp3", Icons.Rounded.FlutterDash),
                AmbientSoundItem("whale", "Whale", "animals", "Animals", "sounds/animals/whale.mp3", Icons.Rounded.Waves),
                AmbientSoundItem("beehive", "Beehive", "animals", "Animals", "sounds/animals/beehive.mp3", Icons.Rounded.EmojiNature),
                AmbientSoundItem("woodpecker", "Woodpecker", "animals", "Animals", "sounds/animals/woodpecker.mp3", Icons.Rounded.FlutterDash),
                AmbientSoundItem("chickens", "Chickens", "animals", "Animals", "sounds/animals/chickens.mp3", Icons.Rounded.FlutterDash),
                AmbientSoundItem("cows", "Cows", "animals", "Animals", "sounds/animals/cows.mp3", Icons.Rounded.CrueltyFree),
                AmbientSoundItem("sheep", "Sheep", "animals", "Animals", "sounds/animals/sheep.mp3", Icons.Rounded.CrueltyFree)
            )
        ),
        AmbientSoundCategory(
            id = "urban",
            title = "Urban",
            icon = Icons.Rounded.LocationCity,
            sounds = listOf(
                AmbientSoundItem("highway", "Highway", "urban", "Urban", "sounds/urban/highway.mp3", Icons.Rounded.DirectionsCar),
                AmbientSoundItem("road", "Road", "urban", "Urban", "sounds/urban/road.mp3", Icons.AutoMirrored.Rounded.DirectionsWalk),
                AmbientSoundItem("ambulance-siren", "Ambulance Siren", "urban", "Urban", "sounds/urban/ambulance-siren.mp3", Icons.Rounded.Campaign),
                AmbientSoundItem("busy-street", "Busy Street", "urban", "Urban", "sounds/urban/busy-street.mp3", Icons.Rounded.GraphicEq),
                AmbientSoundItem("crowd", "Crowd", "urban", "Urban", "sounds/urban/crowd.mp3", Icons.Rounded.Groups),
                AmbientSoundItem("traffic", "Traffic", "urban", "Urban", "sounds/urban/traffic.mp3", Icons.Rounded.Traffic),
                AmbientSoundItem("fireworks", "Fireworks", "urban", "Urban", "sounds/urban/fireworks.mp3", Icons.Rounded.AutoAwesome)
            )
        ),
        AmbientSoundCategory(
            id = "places",
            title = "Places",
            icon = Icons.Rounded.Place,
            sounds = listOf(
                AmbientSoundItem("cafe", "Cafe", "places", "Places", "sounds/places/cafe.mp3", Icons.Rounded.LocalCafe, R.raw.moodist_cafe),
                AmbientSoundItem("airport", "Airport", "places", "Places", "sounds/places/airport.mp3", Icons.Rounded.Flight),
                AmbientSoundItem("church", "Church", "places", "Places", "sounds/places/church.mp3", Icons.Rounded.Church),
                AmbientSoundItem("temple", "Temple", "places", "Places", "sounds/places/temple.mp3", Icons.Rounded.TempleBuddhist),
                AmbientSoundItem("construction-site", "Construction Site", "places", "Places", "sounds/places/construction-site.mp3", Icons.Rounded.Construction),
                AmbientSoundItem("underwater", "Underwater", "places", "Places", "sounds/places/underwater.mp3", Icons.Rounded.ScubaDiving),
                AmbientSoundItem("crowded-bar", "Crowded Bar", "places", "Places", "sounds/places/crowded-bar.mp3", Icons.Rounded.SportsBar),
                AmbientSoundItem("night-village", "Night Village", "places", "Places", "sounds/places/night-village.mp3", Icons.Rounded.Landscape),
                AmbientSoundItem("subway-station", "Subway Station", "places", "Places", "sounds/places/subway-station.mp3", Icons.Rounded.DirectionsSubway),
                AmbientSoundItem("office", "Office", "places", "Places", "sounds/places/office.mp3", Icons.Rounded.Business),
                AmbientSoundItem("supermarket", "Supermarket", "places", "Places", "sounds/places/supermarket.mp3", Icons.Rounded.ShoppingBasket),
                AmbientSoundItem("carousel", "Carousel", "places", "Places", "sounds/places/carousel.mp3", Icons.Rounded.Toys),
                AmbientSoundItem("laboratory", "Laboratory", "places", "Places", "sounds/places/laboratory.mp3", Icons.Rounded.Science),
                AmbientSoundItem("laundry-room", "Laundry Room", "places", "Places", "sounds/places/laundry-room.mp3", Icons.Rounded.LocalLaundryService),
                AmbientSoundItem("restaurant", "Restaurant", "places", "Places", "sounds/places/restaurant.mp3", Icons.Rounded.Restaurant),
                AmbientSoundItem("library", "Library", "places", "Places", "sounds/places/library.mp3", Icons.AutoMirrored.Rounded.MenuBook)
            )
        ),
        AmbientSoundCategory(
            id = "transport",
            title = "Transport",
            icon = Icons.Rounded.DirectionsCar,
            sounds = listOf(
                AmbientSoundItem("train", "Train", "transport", "Transport", "sounds/transport/train.mp3", Icons.Rounded.Train),
                AmbientSoundItem("inside-a-train", "Inside a Train", "transport", "Transport", "sounds/transport/inside-a-train.mp3", Icons.Rounded.AirportShuttle),
                AmbientSoundItem("airplane", "Airplane", "transport", "Transport", "sounds/transport/airplane.mp3", Icons.Rounded.Flight),
                AmbientSoundItem("submarine", "Submarine", "transport", "Transport", "sounds/transport/submarine.mp3", Icons.Rounded.DirectionsBoat),
                AmbientSoundItem("sailboat", "Sailboat", "transport", "Transport", "sounds/transport/sailboat.mp3", Icons.Rounded.Sailing),
                AmbientSoundItem("rowing-boat", "Rowing Boat", "transport", "Transport", "sounds/transport/rowing-boat.mp3", Icons.Rounded.DirectionsBoat)
            )
        ),
        AmbientSoundCategory(
            id = "things",
            title = "Things",
            icon = Icons.Rounded.SmartToy,
            sounds = listOf(
                AmbientSoundItem("keyboard", "Keyboard", "things", "Things", "sounds/things/keyboard.mp3", Icons.Rounded.Keyboard),
                AmbientSoundItem("typewriter", "Typewriter", "things", "Things", "sounds/things/typewriter.mp3", Icons.Rounded.Keyboard),
                AmbientSoundItem("paper", "Paper", "things", "Things", "sounds/things/paper.mp3", Icons.Rounded.Description),
                AmbientSoundItem("clock", "Clock", "things", "Things", "sounds/things/clock.mp3", Icons.Rounded.Schedule),
                AmbientSoundItem("wind-chimes", "Wind Chimes", "things", "Things", "sounds/things/wind-chimes.mp3", Icons.Rounded.MusicNote),
                AmbientSoundItem("singing-bowl", "Singing Bowl", "things", "Things", "sounds/things/singing-bowl.mp3", Icons.Rounded.Spa),
                AmbientSoundItem("ceiling-fan", "Ceiling Fan", "things", "Things", "sounds/things/ceiling-fan.mp3", Icons.Rounded.WindPower),
                AmbientSoundItem("dryer", "Dryer", "things", "Things", "sounds/things/dryer.mp3", Icons.Rounded.LocalLaundryService),
                AmbientSoundItem("slide-projector", "Slide Projector", "things", "Things", "sounds/things/slide-projector.mp3", Icons.Rounded.VideoCameraBack),
                AmbientSoundItem("boiling-water", "Boiling Water", "things", "Things", "sounds/things/boiling-water.mp3", Icons.Rounded.WaterDrop),
                AmbientSoundItem("bubbles", "Bubbles", "things", "Things", "sounds/things/bubbles.mp3", Icons.Rounded.BubbleChart),
                AmbientSoundItem("tuning-radio", "Tuning Radio", "things", "Things", "sounds/things/tuning-radio.mp3", Icons.Rounded.Radio),
                AmbientSoundItem("morse-code", "Morse Code", "things", "Things", "sounds/things/morse-code.mp3", Icons.Rounded.Radio),
                AmbientSoundItem("washing-machine", "Washing Machine", "things", "Things", "sounds/things/washing-machine.mp3", Icons.Rounded.LocalLaundryService),
                AmbientSoundItem("vinyl-effect", "Vinyl Effect", "things", "Things", "sounds/things/vinyl-effect.mp3", Icons.Rounded.Storefront),
                AmbientSoundItem("windshield-wipers", "Windshield Wipers", "things", "Things", "sounds/things/windshield-wipers.mp3", Icons.Rounded.DirectionsCar)
            )
        ),
        AmbientSoundCategory(
            id = "noise",
            title = "Noise",
            icon = Icons.Rounded.GraphicEq,
            sounds = listOf(
                AmbientSoundItem("white-noise", "White Noise", "noise", "Noise", "sounds/noise/white-noise.wav", Icons.Rounded.GraphicEq),
                AmbientSoundItem("pink-noise", "Pink Noise", "noise", "Noise", "sounds/noise/pink-noise.wav", Icons.Rounded.GraphicEq),
                AmbientSoundItem("brown-noise", "Brown Noise", "noise", "Noise", "sounds/noise/brown-noise.wav", Icons.Rounded.GraphicEq)
            )
        )
    )

    val allSounds: List<AmbientSoundItem> = categories.flatMap { it.sounds }
    val byId: Map<String, AmbientSoundItem> = allSounds.associateBy { it.id }
}
