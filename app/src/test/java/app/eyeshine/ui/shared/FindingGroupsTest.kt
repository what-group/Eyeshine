package app.eyeshine.ui.shared

import app.eyeshine.data.StoredFinding
import app.eyeshine.model.Finding
import app.eyeshine.model.FindingKind
import app.eyeshine.model.FindingLevel
import org.junit.Assert.assertEquals
import org.junit.Test

class FindingGroupsTest {
    private fun stored(id: Long, kind: FindingKind) =
        StoredFinding(id, Finding("$kind:$id", kind, FindingLevel.LOOK_CLOSER, "", emptyList()), id, null, null, false)

    private fun idsBySort(vararg kinds: FindingKind) =
        groupFindings(kinds.mapIndexed { i, kind -> stored(i.toLong(), kind) }).map { (sort, list) -> sort to list.map { it.id } }

    @Test
    fun `shines between other findings become one group`() {
        assertEquals(
            listOf(FindingSort.LENS to listOf(0L, 2L, 3L), FindingSort.NETWORK to listOf(1L)),
            idsBySort(FindingKind.LENS_GLINT, FindingKind.LAN_DEVICE, FindingKind.LENS_GLINT, FindingKind.LENS_GLINT),
        )
    }

    @Test
    fun `every power cut result is one sort`() {
        assertEquals(
            listOf(FindingSort.POWER_CUT to listOf(0L, 1L, 2L)),
            idsBySort(FindingKind.UNPLUG_NOTHING, FindingKind.UNPLUG_VANISHED, FindingKind.UNPLUG_MAGNETIC),
        )
    }

    @Test
    fun `nothing found makes no groups`() {
        assertEquals(emptyList<Pair<FindingSort, List<Long>>>(), idsBySort())
    }
}
