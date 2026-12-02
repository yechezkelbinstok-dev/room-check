package com.roomcheck.app

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.roomcheck.app.data.AppViewModel
import com.roomcheck.app.data.Mark
import com.roomcheck.app.data.NightStore
import com.roomcheck.app.data.Release
import com.roomcheck.app.data.Roster
import com.roomcheck.app.data.RoomMode
import com.roomcheck.app.ui.AddTimeContent
import com.roomcheck.app.ui.CheckScreen
import com.roomcheck.app.ui.FindBar
import com.roomcheck.app.ui.NamesScreen
import com.roomcheck.app.ui.QuickMarkScreen
import com.roomcheck.app.ui.RoomCheckTheme
import com.roomcheck.app.ui.SettingsScreen
import com.roomcheck.app.ui.TimesScreen
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * The whole app screen, rendered exactly as the phone will draw it - top bar, time tabs, room
 * chips, floor plan and bottom bar together. The floor-plan test alone could not catch a control
 * squeezed by the bar above it, because it never drew the bar.
 */
class AppScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5,
        theme = "android:Theme.Material.Light.NoActionBar"
    )

    @get:Rule
    val folder = TemporaryFolder()

    private fun viewModel(): AppViewModel = testVm(NightStore(folder.newFolder()))

    @Test
    fun checkScreen() {
        val vm = viewModel()
        paparazzi.snapshot(name = "check-empty") {
            RoomCheckTheme { CheckScreen(vm) }
        }
    }

    /** Friday night: Shabbos, with nothing to mark. */
    @Test
    fun shabbosNight() {
        val vm = testVm(NightStore(folder.newFolder()), java.time.LocalDateTime.parse("2026-10-23T23:00"))
        paparazzi.snapshot(name = "check-shabbos") { RoomCheckTheme { CheckScreen(vm) } }
    }

    /** Sunday night in the Shabbos off: the break's own name. */
    @Test
    fun shabbosOffNight() {
        val vm = testVm(NightStore(folder.newFolder()), java.time.LocalDateTime.parse("2026-11-08T23:00"))
        paparazzi.snapshot(name = "check-shabbos-off") { RoomCheckTheme { CheckScreen(vm) } }
    }

    /** Thursday night: its own two rounds, 12:45 and 1:00, in place of the three. */
    @Test
    fun thursdayNight() {
        val vm = testVm(NightStore(folder.newFolder()), java.time.LocalDateTime.parse("2026-10-29T23:00"))
        vm.setMark("p2", "1245", Mark.IN)
        vm.setMark("p1", "1245", Mark.OUT)
        paparazzi.snapshot(name = "check-thursday") {
            RoomCheckTheme { CheckScreen(vm) }
        }
    }

    /**
     * A night from November, on its standing three - 11:00, 11:15 and 11:45 - on Room 7, with its
     * preset under the room's name and tapped for this round.
     */
    @Test
    fun presets() {
        val vm = testVm(NightStore(folder.newFolder()), java.time.LocalDateTime.parse("2026-11-02T23:20"))
        vm.applyPreset(Roster.PRESETS[0], vm.state.value.curSlot)
        vm.jumpRoom(6)
        paparazzi.snapshot(name = "check-presets") {
            RoomCheckTheme { CheckScreen(vm) }
        }
    }

    /** A partly-checked room: the states an actual bed check produces, not a blank slate. */
    @Test
    fun checkScreenInProgress() {
        val vm = viewModel()
        val slot = vm.state.value.curSlot
        vm.setMark("p2", slot, Mark.IN)
        vm.setMark("p1", slot, Mark.OUT)
        vm.setMark("p3", slot, Mark.EXC)
        paparazzi.snapshot(name = "check-in-progress") {
            RoomCheckTheme { CheckScreen(vm) }
        }
    }

    /** In the dorm beside in and out, on the beds, the room chips and the counts. */
    @Test
    fun inTheDorm() {
        val vm = viewModel()
        val slot = vm.state.value.curSlot
        vm.setMark("p2", slot, Mark.IN)
        vm.setMark("p4", slot, Mark.IN)
        vm.setMark("p1", slot, Mark.DORM)
        vm.setMark("p3", slot, Mark.OUT)
        vm.setMark("p26", slot, Mark.IN)                                          // room 7: half in, half in the dorm
        vm.setMark("p25", slot, Mark.DORM)
        vm.setMark("p10", slot, Mark.DORM)                                        // room 3: one in the dorm, the rest unmarked
        paparazzi.snapshot(name = "check-dorm") {
            RoomCheckTheme { CheckScreen(vm) }
        }
    }

    /** Room buttons split by their marks: red for out, green for in, white for not marked yet. */
    @Test
    fun roomsSplitByShareMissing() {
        val vm = viewModel()
        val slot = vm.state.value.curSlot
        val out = listOf("p1", "p5", "p6", "p9", "p10", "p11", "p13", "p14", "p15", "p16")
        listOf("p1", "p2", "p3", "p4", "p5", "p6", "p7", "p8", "p9", "p10", "p11", "p12", "p13", "p14", "p15", "p16",
            "p17", "p18", "p19", "p20").forEach { vm.setMark(it, slot, if (it in out) Mark.OUT else Mark.IN) }
        listOf("p23", "p24", "p22").forEach { vm.setMark(it, slot, Mark.IN) }   // room 6: 3 of 4 in, 1 unmarked
        vm.setMark("p25", slot, Mark.OUT)                                         // room 7: 1 out, 1 unmarked
        vm.jumpRoom(7)
        paparazzi.snapshot(name = "check-rooms-split") {
            RoomCheckTheme { CheckScreen(vm) }
        }
    }

    /** The all-rooms scroll mode, where several plans share the screen. */
    @Test
    fun scrollMode() {
        val vm = viewModel()
        vm.setMode(RoomMode.SCROLL)
        paparazzi.snapshot(name = "check-scroll") {
            RoomCheckTheme { CheckScreen(vm) }
        }
    }

    /** The deepest room in the plan - the one most likely to crowd the bars around it. */
    @Test
    fun deepestRoom() {
        val vm = viewModel()
        vm.jumpRoom(Roster.PLAN.indexOfFirst { it.h == Roster.PLAN.maxOf { r -> r.h } })
        paparazzi.snapshot(name = "check-deepest-room") {
            RoomCheckTheme { CheckScreen(vm) }
        }
    }

    /**
     * The box of bochurim often out beside the plan, some of them marked: Liberow in the dorm,
     * Stolik out, Shlomo Altein in - on the widest room and the deepest, where the plan gives up
     * the most to it.
     */
    @Test
    fun oftenOut() {
        val vm = viewModel()
        vm.setSettings { it.copy(oftenOutOpen = true) }
        val sid = vm.state.value.curSlot
        vm.setMark("p25", sid, Mark.DORM)
        vm.setMark("p6", sid, Mark.OUT)
        vm.setMark("p1", sid, Mark.IN)
        vm.jumpRoom(Roster.PLAN.indexOfFirst { it.w == Roster.PLAN.maxOf { r -> r.w } })
        paparazzi.snapshot(name = "check-often-out-wide") { RoomCheckTheme { CheckScreen(vm) } }
        vm.jumpRoom(Roster.PLAN.indexOfFirst { it.h == Roster.PLAN.maxOf { r -> r.h } })
        paparazzi.snapshot(name = "check-often-out-deep") { RoomCheckTheme { CheckScreen(vm) } }
    }

    /** The widest room - drawn to the same page width, so its cards have the least room. */
    @Test
    fun widestRoom() {
        val vm = viewModel()
        vm.jumpRoom(Roster.PLAN.indexOfFirst { it.w == Roster.PLAN.maxOf { r -> r.w } })
        paparazzi.snapshot(name = "check-widest-room") {
            RoomCheckTheme { CheckScreen(vm) }
        }
    }

    /** The plan with Hebrew names switched on - the longest names in the narrowest cards. */
    @Test
    fun hebrewPlan() {
        val vm = viewModel()
        vm.setSettings { it.copy(hebrewOnPlan = true) }
        vm.jumpRoom(4)
        paparazzi.snapshot(name = "check-hebrew") {
            RoomCheckTheme { CheckScreen(vm) }
        }
    }

    /**
     * The closed, read-only night. It had no snapshot until its list turned out to be clipping
     * its own last rooms away, which is exactly the kind of thing only a render shows.
     */
    @Test
    fun closedNight() {
        val vm = viewModel()
        val slot = vm.state.value.curSlot
        Roster.PEOPLE.forEach { vm.setMark(it.id, slot, Mark.IN) }
        listOf("p3", "p11", "p24").forEach { vm.setMark(it, slot, Mark.OUT) }
        vm.closeNight()
        paparazzi.snapshot(name = "closed-night") {
            RoomCheckTheme { CheckScreen(vm) }
        }
    }

    private val newer = Release("1.17.0", 45, "RoomCheck-1.17.0.apk", 11_000_000, "0".repeat(64))

    /** A newer build on the site: the bar under the date, with the button that takes it. */
    @Test
    fun checkScreenUpdateReady() {
        val vm = viewModel()
        vm.offerUpdate(newer)
        paparazzi.snapshot(name = "check-update-ready") {
            RoomCheckTheme { CheckScreen(vm) }
        }
    }

    @Test
    fun settingsUpdateReady() {
        val vm = viewModel()
        vm.offerUpdate(newer)
        // the App section is at the foot of Settings, under the first screenful: drawn tall, and
        // the bottom of it shown
        paparazzi.snapshot(name = "settings-update-ready") {
            RoomCheckTheme {
                Box(Modifier.fillMaxSize().wrapContentHeight(Alignment.Bottom, unbounded = true)) {
                    Box(Modifier.requiredHeight(1500.dp)) { SettingsScreen(vm) }
                }
            }
        }
    }

    @Test
    fun settingsScreen() {
        val vm = viewModel()
        paparazzi.snapshot(name = "settings") {
            RoomCheckTheme { SettingsScreen(vm) }
        }
    }

    /** Tonight's rounds, with an extra one added and the picture narrowed to two. */
    @Test
    fun timesScreen() {
        val vm = viewModel()
        vm.addRoundTonight("0130")
        vm.toggleSheetSlot("1115")
        vm.toggleSheetSlot("1130")
        paparazzi.snapshot(name = "times") {
            RoomCheckTheme { TimesScreen(vm) }
        }
    }

    /** Marking with four rounds instead of three - the tabs have to hold one more. */
    @Test
    fun fourRounds() {
        val vm = viewModel()
        vm.addRoundTonight("0130")
        paparazzi.snapshot(name = "check-four-rounds") {
            RoomCheckTheme { CheckScreen(vm) }
        }
    }

    /** The add-a-time dialog's contents - a clock, the way a clock app does it. */
    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    @Test
    fun addTimeDialog() {
        paparazzi.snapshot(name = "add-time") {
            RoomCheckTheme {
                androidx.compose.material3.Surface {
                    AddTimeContent(
                        androidx.compose.material3.rememberTimePickerState(23, 30, false)
                    )
                }
            }
        }
    }

    /** The search list part-way through a name, which is the state it is actually used in. */
    @Test
    fun findBar() {
        val vm = viewModel()
        val st = vm.state.value
        paparazzi.snapshot(name = "find-bar") {
            RoomCheckTheme {
                androidx.compose.material3.Surface {
                    FindBar(vm, st, vm.logic(st), initialQuery = "men") {}
                }
            }
        }
    }

    /** Search has jumped to Wolfe in Room 8 and ringed him. */
    @Test
    fun foundPerson() {
        val vm = viewModel()
        vm.findPerson("p11")
        paparazzi.snapshot(name = "found-person") {
            RoomCheckTheme { CheckScreen(vm) }
        }
    }

    /** The who's-missing list, with two names picked. */
    @Test
    fun quickMark() {
        val vm = viewModel()
        paparazzi.snapshot(name = "quick-mark") {
            RoomCheckTheme { QuickMarkScreen(vm) }
        }
    }

    @Test
    fun namesScreen() {
        val vm = viewModel()
        paparazzi.snapshot(name = "names") {
            RoomCheckTheme { NamesScreen(vm) }
        }
    }
}
