package org.mwave.seqtik.project

import org.junit.Assert.*
import org.junit.Test
import org.mwave.seqtik.multihead.HeadSettings
import org.mwave.seqtik.tik.*

class ProjectJsonTest {
    private val source = ProjectDocument("Proyecto ñ 🎵", "123.125",
        Phrase("frase", 7680, listOf(Note("n\"\\1", 0, 240, 0, 1), Note("n2", 120, 7680, 127, 127))),
        listOf(
            HeadSettings("A", "slot-1", 3, rate = Rational.of(2, 3), direction = Direction.REV,
                phase = Rational.of(-1, 3), transpose = 7, gatePercent = 80, levelPercent = 91),
            HeadSettings("B", "slot-2", 1, mute = true, solo = true, direction = Direction.PING),
            HeadSettings("C", "", enabled = false),
            HeadSettings("D", "slot-1", 3, enabled = false),
        ),
        listOf(LogicalRoute("slot-1", TransportHint.USB, InstrumentHint.FM1, 3),
            LogicalRoute("slot-2", TransportHint.BLE, InstrumentHint.TD3_MONO, 1, SavedMonoPolicy.LAST)))

    private fun json(p: ProjectDocument = source) = ProjectJson.encode(p).toString(Charsets.UTF_8)
    private fun decode(s: String) = ProjectJson.decode(s.toByteArray(Charsets.UTF_8))
    private fun rejects(s: String) {
        assertThrows(IllegalArgumentException::class.java) { decode(s) }
    }

    @Test fun roundTripRetainsMusicalParametersAndLogicalRoutesExactly() {
        val bytes = ProjectJson.encode(source)
        assertEquals(source, ProjectJson.decode(bytes))
        assertArrayEquals(bytes, ProjectJson.encode(ProjectJson.decode(bytes)))
        assertTrue(json().contains("\"schemaVersion\":1"))
        assertTrue(json().contains("\"ppqn\":960"))
        assertFalse(json().contains("\"session\""))
        assertFalse(json().contains("\"generation\""))
    }

    @Test fun whitespaceAndObjectOrderAreNotSignificant() {
        val original = json()
        val reordered = original.replace("\"schemaVersion\":1,\"id\":", "\"id\":")
            .dropLast(1) + ",\"schemaVersion\":1}"
        assertEquals(source, decode(" \r\n" + reordered + "\t "))
    }

    @Test fun unknownVersionAndMalformedSchemaFailWithoutDefaulting() {
        rejects(json().replace("\"schemaVersion\":1", "\"schemaVersion\":2"))
        rejects(json().replace("\"schemaVersion\":1", "\"schemaVersion\":0"))
        rejects(json().replace("\"ppqn\":960", "\"ppqn\":480"))
        rejects(json().replace("\"ppqn\":960", "\"ppqn\":\"960\""))
        rejects(json().replace("\"ppqn\":960,", ""))
        rejects(json().dropLast(1) + ",\"extra\":true}")
        rejects(json().replace("\"schemaVersion\":1", "\"schemaVersion\":1,\"schemaVersion\":1"))
        rejects(json().replace("\"tempoBpm\":\"123.125\"", "\"tempoBpm\":123"))
    }

    @Test fun invalidMusicalValuesAndUnresolvedReferencesReject() {
        rejects(json().replace("\"pitch\":127", "\"pitch\":128"))
        rejects(json().replace("\"durationTicks\":240", "\"durationTicks\":0"))
        rejects(json().replace("\"rateDenominator\":\"3\"", "\"rateDenominator\":\"0\""))
        rejects(json().replace("\"rateNumerator\":\"2\"", "\"rateNumerator\":\"99\""))
        rejects(json().replace("\"routeId\":\"slot-1\"", "\"routeId\":\"android-42\""))
        rejects(json().replace("\"phraseId\":\"frase\"", "\"phraseId\":\"missing\""))
        rejects(json().replace("\"tempoBpm\":\"123.125\"", "\"tempoBpm\":\"0\""))
        rejects(json().replace("\"gate\":80", "\"gate\":0"))
    }

    @Test fun parserRejectsTruncationTrailingDataDepthAndInvalidUtf8() {
        rejects(json().dropLast(1))
        rejects(json() + "{}")
        rejects(json().dropLast(1) + ",}")
        rejects(json().replace("\"ppqn\":960", "\"ppqn\":0960"))
        rejects(json().replace("\"ppqn\":960", "\"ppqn\":960.0"))
        rejects("[".repeat(30) + "0" + "]".repeat(30))
        assertThrows(IllegalArgumentException::class.java) { ProjectJson.decode(byteArrayOf(0xC3.toByte(), 0x28)) }
        assertThrows(IllegalArgumentException::class.java) { ProjectJson.decode(ByteArray(ProjectJson.MAX_BYTES + 1)) }
    }

    @Test fun emptyPhraseListAndUnpairedUnicodeAreRejected() {
        val original = json()
        val start = original.indexOf("\"phrases\":")
        val end = original.indexOf(",\"heads\":")
        rejects(original.substring(0, start) + "\"phrases\":[]" + original.substring(end))
        rejects(original.replace("\"id\":\"frase\"", "\"id\":\"\\ud800\""))
        assertThrows(IllegalArgumentException::class.java) {
            ProjectJson.encode(source.copy(id = "\ud800"))
        }
    }

    @Test fun logicalSlotAndChannelValidationAlsoAppliesToEncoding() {
        assertThrows(IllegalArgumentException::class.java) {
            ProjectJson.encode(source.copy(routes = listOf(LogicalRoute("physical-device-address"))))
        }
        assertThrows(IllegalArgumentException::class.java) {
            ProjectJson.encode(source.copy(heads = source.heads.map { if (it.id == "A") it.copy(channel = 2) else it }))
        }
        assertThrows(IllegalArgumentException::class.java) {
            ProjectJson.encode(source.copy(heads = listOf(source.heads.first(), source.heads.first())))
        }
    }

    @Test fun maximumNotesAndEmptyUnassignedDraftAreSupported() {
        val notes = List(4096) { Note("n$it", 0, 240, 60) }
        val full = source.copy(phrase = source.phrase.copy(notes = notes))
        assertEquals(full, ProjectJson.decode(ProjectJson.encode(full)))
        val empty = ProjectDocument("empty", "120", Phrase("p", 3840, emptyList()),
            listOf(HeadSettings("A", "")), emptyList())
        assertEquals(empty, ProjectJson.decode(ProjectJson.encode(empty)))
        assertThrows(IllegalArgumentException::class.java) {
            ProjectJson.encode(full.copy(phrase = full.phrase.copy(notes = notes + Note("extra", 0, 1, 60))))
        }
    }
}
