package net.ucucraft.mobs.variant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class TuneTest {
    /** Little-endian writer for Note Block Studio files. */
    private static final class Nbs {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();

        Nbs b(int v) { out.write(v); return this; }
        Nbs s(int v) { return raw(ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort((short) v).array()); }
        Nbs i(int v) { return raw(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array()); }
        Nbs str(String v) { byte[] b = v.getBytes(StandardCharsets.UTF_8); i(b.length); return raw(b); }
        Nbs raw(byte[] b) { out.write(b, 0, b.length); return this; }
    }

    /** Two layers; F#4 harp at tick 0, a bass A4 an octave too high at tick 2, a custom instrument at tick 3. */
    private static byte[] modern() {
        var f = new Nbs().s(0).b(5).b(16).s(4).s(2).str("Song").str("").str("").str("").s(1000)
                .b(0).b(1).b(4).i(0).i(0).i(0).i(0).i(0).str("").b(0).b(0).s(0);
        f.s(1).s(1).b(0).b(45).b(100).b(100).s(0).s(0);             // tick 0, layer 0: harp F#4
        f.s(2).s(2).b(1).b(60).b(50).b(100).s(0).s(0);              // tick 2, layer 1: bass key 60 at velocity 50
        f.s(1).s(1).b(16).b(45).b(100).b(100).s(0).s(0);            // tick 3: custom instrument
        f.s(0);
        f.str("Lead").b(0).b(100).b(100).str("Bass").b(0).b(50).b(100);
        return f.out.toByteArray();
    }

    @Test
    void readsANoteBlockStudioSong() {
        Tune t = Tune.nbs(modern());
        assertEquals(2, t.notes().size(), "custom instruments are left out");
        var lead = t.notes().get(0);
        assertEquals(0, lead.step());
        assertEquals("minecraft:block.note_block.harp", lead.sound());
        assertEquals(1f, lead.pitch(), 1e-4);
        var bass = t.notes().get(1);
        assertEquals(4, bass.step(), "tick 2 at 10 ticks a second is server tick 4");
        assertEquals("minecraft:block.note_block.bass", bass.sound());
        assertEquals(Math.pow(2, 3 / 12.0), bass.pitch(), 1e-4, "key 60 moves down an octave into range");
        assertEquals(.25f, bass.gain(), 1e-4, "velocity 50 on a layer at 50");
        assertEquals(8, t.ticks());
    }

    @Test
    void readsTheClassicFormat() {
        var f = new Nbs().s(4).s(1).str("Old").str("").str("").str("").s(500)
                .b(0).b(1).b(4).i(0).i(0).i(0).i(0).i(0).str("");
        f.s(1).s(1).b(13).b(33).s(0);                              // tick 0: bit F#3
        f.s(3).s(1).b(4).b(57).s(0);                               // tick 3: hat F#5
        f.s(0);
        Tune t = Tune.nbs(f.out.toByteArray());
        assertEquals(2, t.notes().size());
        assertEquals(.5f, t.notes().get(0).pitch(), 1e-4);
        assertEquals(12, t.notes().get(1).step(), "tick 3 at 5 ticks a second");
        assertEquals(2f, t.notes().get(1).pitch(), 1e-4);
    }

    @Test
    void refusesOtherFiles() {
        assertThrows(IllegalArgumentException.class, () -> Tune.nbs("not a song".getBytes(StandardCharsets.UTF_8)));
    }
}
