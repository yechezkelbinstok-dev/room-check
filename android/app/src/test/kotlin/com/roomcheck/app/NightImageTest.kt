package com.roomcheck.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.roomcheck.app.data.AppViewModel
import com.roomcheck.app.data.Mark
import com.roomcheck.app.data.NightStore
import com.roomcheck.app.data.Roster
import com.roomcheck.app.util.NightImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * The sendable sheet, rendered for real and drawn into a snapshot so it can be looked at. It is a
 * Bitmap, not Compose, so nothing else in the app would ever show it to me.
 */
class NightImageTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    @get:Rule
    val folder = TemporaryFolder()

    /** Two rounds walked in full, 12:00 not started - the state you copy from most nights. */
    private fun halfCheckedNight(): AppViewModel {
        val vm = testVm(NightStore(folder.newFolder()))
        listOf("1115", "1130").forEach { sid ->
            Roster.PEOPLE.forEach { vm.setMark(it.id, sid, Mark.IN) }
        }
        listOf("p3", "p6", "p11", "p19", "p24", "p29").forEach { vm.setMark(it, "1115", Mark.OUT) }
        vm.setMark("p8", "1115", Mark.EXC)
        listOf("p13", "p24", "p29").forEach { vm.setMark(it, "1130", Mark.OUT) }
        vm.toggleAway("p31")
        return vm
    }

    /**
     * The picture has to be readable in the chat thread without opening it, and a thread crops
     * anything much taller than about 1.4x its width. Checked on the worst night there is - every
     * name missing at every time, which is what makes the summary at the top run longest.
     */
    @Test
    fun neverTallerThanAChatPreviewShows() {
        listOf(halfCheckedNight(), everybodyMissing()).forEach { vm ->
          listOf(false, true).forEach { heb ->
            val state = vm.state.value
            val bmp = NightImage.render(vm.logic(state), state.dateKey, heb)
            val ratio = bmp.height.toFloat() / bmp.width
            assertEquals("ratio was $ratio (${bmp.width}x${bmp.height}) hebrew=$heb", true, ratio <= 1.35f)
          }
        }
    }

    private fun everybodyMissing(): AppViewModel {
        val vm = testVm(NightStore(folder.newFolder()))
        Roster.SIDS.forEach { sid -> Roster.PEOPLE.forEach { vm.setMark(it.id, sid, Mark.OUT) } }
        return vm
    }

    /** The same night in Hebrew, which is what most of these are going to be sent as. */
    @Test
    fun sendableSheetHebrew() {
        val vm = halfCheckedNight()
        val state = vm.state.value
        paparazzi.snapshot(name = "sheet-hebrew") {
            val bmp = NightImage.render(vm.logic(state), state.dateKey, hebrew = true)
            dump(bmp, "night-image-hebrew.png")
            Image(bmp.asImageBitmap(), null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
        }
    }

    /** Nobody out all night, some in the dorm: no missing section, the dorm one alone. */
    @Test
    fun dormOnlySheet() {
        val vm = testVm(NightStore(folder.newFolder()))
        Roster.PEOPLE.forEach { vm.setMark(it.id, "1115", Mark.IN) }
        listOf("p5", "p7").forEach { vm.setMark(it, "1115", Mark.DORM) }
        val state = vm.state.value
        paparazzi.snapshot(name = "sheet-dorm-only-hebrew") {
            val bmp = NightImage.render(vm.logic(state), state.dateKey, hebrew = true)
            Image(bmp.asImageBitmap(), null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
        }
    }

    /** Mixed: 11:15 has someone out and someone in the dorm, 11:30 only the dorm, 12:00 everybody there. */
    @Test
    fun mixedSheet() {
        val vm = testVm(NightStore(folder.newFolder()))
        listOf("1115", "1130", "1200").forEach { sid -> Roster.PEOPLE.forEach { vm.setMark(it.id, sid, Mark.IN) } }
        vm.setMark("p1", "1115", Mark.OUT)
        vm.setMark("p5", "1115", Mark.DORM)
        vm.setMark("p7", "1130", Mark.DORM)
        val state = vm.state.value
        paparazzi.snapshot(name = "sheet-mixed-hebrew") {
            val bmp = NightImage.render(vm.logic(state), state.dateKey, hebrew = true)
            Image(bmp.asImageBitmap(), null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
        }
    }

    /** Some in the dorm but not in their rooms: amber on the sheet and under each time. */
    @Test
    fun dormSheet() {
        val vm = halfCheckedNight()
        listOf("p2", "p20").forEach { vm.setMark(it, "1115", Mark.DORM) }
        Roster.PEOPLE.forEach { vm.setMark(it.id, "1200", Mark.IN) }
        vm.setMark("p13", "1130", Mark.DORM)
        vm.setMark("p7", "1200", Mark.DORM)
        val state = vm.state.value
        listOf(false to "sheet-dorm", true to "sheet-dorm-hebrew").forEach { (heb, name) ->
            paparazzi.snapshot(name = name) {
                val bmp = NightImage.render(vm.logic(state), state.dateKey, hebrew = heb)
                dump(bmp, "night-image-$name.png")
                Image(bmp.asImageBitmap(), null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
            }
        }
    }

    /** A night with an extra 1:30 round, and the sheet narrowed to just that one. */
    @Test
    fun customTimeSheet() {
        val vm = halfCheckedNight()
        vm.addRoundTonight("0130")
        val slot = "0130"
        Roster.PEOPLE.forEach { vm.setMark(it.id, slot, Mark.IN) }
        listOf("p5", "p22").forEach { vm.setMark(it, slot, Mark.OUT) }
        val state = vm.state.value
        paparazzi.snapshot(name = "sheet-custom-time") {
            val bmp = NightImage.render(vm.logic(state), state.dateKey, false, vm.rounds(state))
            dump(bmp, "night-image-custom.png")
            Image(bmp.asImageBitmap(), null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
        }
        // narrow the picture to the extra round alone, the way the one-off actually gets used
        listOf("1115", "1130", "1200").forEach { vm.toggleSheetSlot(it) }
        val only = vm.state.value
        paparazzi.snapshot(name = "sheet-one-time-only") {
            val bmp = NightImage.render(vm.logic(only), only.dateKey, false, com.roomcheck.app.data.Slots.forSheet(only.night, only.dateKey))
            dump(bmp, "night-image-one-time.png")
            Image(bmp.asImageBitmap(), null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
        }
    }

    /** One round, a long list of missing - the case that left most of the card an empty slab. */
    @Test
    fun oneTimeManyMissing() {
        val vm = testVm(NightStore(folder.newFolder()))
        vm.onlyRoundTonight("1130")
        Roster.PEOPLE.forEach { vm.setMark(it.id, "1130", Mark.IN) }
        listOf("p3", "p6", "p9", "p11", "p14", "p17", "p19", "p24", "p29")
            .forEach { vm.setMark(it, "1130", Mark.OUT) }
        val state = vm.state.value
        paparazzi.snapshot(name = "sheet-one-time-many") {
            val bmp = NightImage.render(vm.logic(state), state.dateKey, true, vm.rounds(state))
            dump(bmp, "night-image-one-many.png")
            Image(bmp.asImageBitmap(), null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
        }
    }

    @Test
    fun worstCaseSheet() {
        val vm = everybodyMissing()
        val state = vm.state.value
        paparazzi.snapshot(name = "sheet-everyone-out") {
            val bmp = NightImage.render(vm.logic(state), state.dateKey)
            dump(bmp, "night-image-worst.png")
            Image(bmp.asImageBitmap(), null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
        }
    }

    /** A round left half-walked still says so, rather than reading as an all-clear. */
    @Test
    fun unwalkedRoomsAreCalledOut() {
        val vm = testVm(NightStore(folder.newFolder()))
        vm.setMark("p1", "1115", Mark.IN)
        val state = vm.state.value
        val text = vm.logic(state).report(state.dateKey)
        assertEquals(true, text.contains("(still to mark: Room 2, Room 3,"))
    }

    @Test
    fun sendableSheet() {
        val vm = halfCheckedNight()
        val state = vm.state.value
        paparazzi.snapshot(name = "sheet") {
            val bmp = NightImage.render(vm.logic(state), state.dateKey)
            // also written out whole: a snapshot crops to the phone screen, and the point of this
            // picture is everything below the fold
            dump(bmp, "night-image.png")
            Image(bmp.asImageBitmap(), null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
        }
    }

    private fun dump(bmp: android.graphics.Bitmap, name: String) {
        val out = java.io.File("build/preview").apply { mkdirs() }
        java.io.FileOutputStream(java.io.File(out, name)).use {
            bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    /** An untouched night, so the empty state of the picture is seen too. */
    @Test
    fun sendableSheetBlank() {
        val vm = testVm(NightStore(folder.newFolder()))
        val state = vm.state.value
        paparazzi.snapshot(name = "sheet-blank") {
            val bmp = NightImage.render(vm.logic(state), state.dateKey)
            Image(bmp.asImageBitmap(), null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
        }
    }

    /** The pasted text, in the exact shape asked for: date, then each time and who was missing, then who is not in town. */
    @Test
    fun copyTextFormat() {
        val vm = halfCheckedNight()
        val state = vm.state.value
        val body = vm.logic(state).report(state.dateKey).lines().drop(1).joinToString("\n")
        assertEquals(
            """
            |
            |11:15
            |Menachem Mendel Piekarski, Menachem Mendel Stolik, Menachem Mendel HaLevi Flint, Leib Meir November, Yehuda Fehler, Asher Wolfe
            |
            |11:30
            |Dovid Altein, Leib Meir November, Yehuda Fehler
            |
            |12:00
            |Not marked
            |
            |Not in town
            |Mordechai Shlomo Smith
            """.trimMargin(),
            body
        )
    }
}
