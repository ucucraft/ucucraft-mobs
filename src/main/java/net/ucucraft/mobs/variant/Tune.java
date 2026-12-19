package net.ucucraft.mobs.variant;

import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

/**
 * A short song played on note block sounds, so it needs no resource pack. Each track names a note
 * block instrument (harp, bass, basedrum, snare, hat, bit, pling, bell, xylophone, cow_bell...;
 * a trailing digit allows two tracks on one instrument) and lists one token per step: a note from
 * F#3 to F#5 such as {@code A4}, {@code C#5} or {@code Bb4}, {@code x} for a drum hit at the
 * instrument's own pitch, or {@code .} for silence. {@code |} between bars is ignored. Players hear
 * it on the music slider (records). {@link #nbs} reads a Note Block Studio song instead.
 */
public final class Tune {
    /** One sound at one step, at a share of the tune's volume. */
    public record Note(int step, String sound, float pitch, float gain) {
        public Note(int step, String sound, float pitch) {
            this(step, sound, pitch, 1);
        }
    }

    /** Note Block Studio's instruments in its own order; the custom ones after them need sounds of their own. */
    static final String[] INSTRUMENTS = {"harp", "bass", "basedrum", "snare", "hat", "guitar", "flute", "bell", "chime",
            "xylophone", "iron_xylophone", "cow_bell", "didgeridoo", "bit", "banjo", "pling"};

    private final List<Note> notes;
    private final int steps, ticksPerStep;

    private Tune(List<Note> notes, int steps, int ticksPerStep) {
        this.notes = List.copyOf(notes);
        this.steps = steps;
        this.ticksPerStep = ticksPerStep;
    }

    public static Tune of(int ticksPerStep, Map<String, String> tracks) {
        var notes = new ArrayList<Note>();
        int steps = 0;
        for (var track : tracks.entrySet()) {
            String instrument = track.getKey().replaceAll("\\d+$", "");
            String sound = "minecraft:block.note_block." + instrument;
            int step = 0;
            for (String token : track.getValue().trim().split("\\s+")) {
                if (token.equals("|")) continue;
                if (!token.equals(".")) notes.add(new Note(step, sound, pitch(token)));
                step++;
            }
            steps = Math.max(steps, step);
        }
        notes.sort(java.util.Comparator.comparingInt(Note::step));
        return new Tune(notes, steps, Math.max(1, ticksPerStep));
    }

    /**
     * A Note Block Studio song (.nbs): the classic format and OpenNBS versions 1 to 5. Each song tick
     * falls on the nearest server tick at the song's tempo; note velocity and layer volume set each
     * note's share of the volume, and keys outside the note block's two octaves move by octaves into
     * them. Notes on custom instruments are left out.
     */
    public static Tune nbs(byte[] data) {
        var in = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        try {
            int version = 0;
            if (in.getShort() == 0) {
                version = in.get() & 0xff;
                in.get();                                   // vanilla instrument count
                if (version >= 3) in.getShort();            // song length
            }
            int layers = in.getShort() & 0xffff;
            for (int i = 0; i < 4; i++) string(in);         // name, author, original author, description
            double tempo = (in.getShort() & 0xffff) / 100.0;
            if (tempo <= 0) tempo = 10;
            in.position(in.position() + 3 + 5 * 4);         // auto-save, its minutes, time signature; five statistics
            string(in);                                     // imported file name
            if (version >= 4) in.position(in.position() + 4); // loop, loop count, loop start
            record Raw(int tick, int layer, int instrument, int key, int velocity, int fine) {}
            var raw = new ArrayList<Raw>();
            int tick = -1;
            for (int jump; (jump = in.getShort()) != 0; ) {
                tick += jump;
                int layer = -1;
                for (int step; (step = in.getShort()) != 0; ) {
                    layer += step;
                    int instrument = in.get() & 0xff, key = in.get() & 0xff, velocity = 100, fine = 0;
                    if (version >= 4) {
                        velocity = in.get() & 0xff;
                        in.get();                           // panning
                        fine = in.getShort();
                    }
                    raw.add(new Raw(tick, layer, instrument, key, velocity, fine));
                }
            }
            float[] volume = new float[Math.max(layers, 1 + raw.stream().mapToInt(Raw::layer).max().orElse(0))];
            java.util.Arrays.fill(volume, 1);
            try {
                for (int i = 0; i < layers; i++) {
                    string(in);
                    if (version >= 4) in.get();             // locked
                    volume[i] = (in.get() & 0xff) / 100f;
                    if (version >= 2) in.get();             // stereo
                }
            } catch (BufferUnderflowException e) {
                // Older files may stop before the layers: every layer at full volume.
            }
            var notes = new ArrayList<Note>();
            for (Raw r : raw) {
                if (r.instrument() >= INSTRUMENTS.length) continue;
                float gain = r.velocity() / 100f * volume[r.layer()];
                if (gain <= 0) continue;
                notes.add(new Note((int) Math.round(r.tick() * 20 / tempo), "minecraft:block.note_block." + INSTRUMENTS[r.instrument()],
                        nbsPitch(r.key(), r.fine()), gain));
            }
            notes.sort(java.util.Comparator.comparingInt(Note::step));
            return new Tune(notes, (int) Math.round((tick + 1) * 20 / tempo), 1);
        } catch (BufferUnderflowException e) {
            throw new IllegalArgumentException("not a Note Block Studio song, or a damaged one");
        }
    }

    private static String string(ByteBuffer in) {
        int length = in.getInt();
        if (length < 0 || length > in.remaining()) throw new BufferUnderflowException();
        byte[] bytes = new byte[length];
        in.get(bytes);
        return new String(bytes, StandardCharsets.UTF_8);
    }

    /** Note block pitch for a Note Block Studio key (45 is F#4) and fine pitch in cents. */
    static float nbsPitch(int key, int cents) {
        double semitones = key - 45 + cents / 100.0;
        while (semitones > 12) semitones -= 12;
        while (semitones < -12) semitones += 12;
        return (float) Math.pow(2, semitones / 12);
    }

    /** Note block pitch for a token: F#3 is 0.5, F#4 is 1, F#5 is 2; {@code x} is 1. */
    static float pitch(String token) {
        if (token.equalsIgnoreCase("x")) return 1;
        String t = token.toUpperCase(Locale.ROOT);
        int semitone = switch (t.charAt(0)) {
            case 'C' -> 0; case 'D' -> 2; case 'E' -> 4; case 'F' -> 5; case 'G' -> 7; case 'A' -> 9; case 'B' -> 11;
            default -> throw new IllegalArgumentException("not a note: " + token);
        };
        int i = 1;
        if (t.length() > 2 && (t.charAt(1) == '#' || t.charAt(1) == 'B')) {
            semitone += t.charAt(1) == '#' ? 1 : -1;
            i = 2;
        }
        int octave = Integer.parseInt(t.substring(i));
        int clicks = Math.clamp((octave + 1) * 12 + semitone - 54, 0, 24);
        return (float) Math.pow(2, (clicks - 12) / 12.0);
    }

    public List<Note> notes() {
        return notes;
    }

    /** Length of one pass in ticks. */
    public int ticks() {
        return steps * ticksPerStep;
    }

    /**
     * Plays the tune {@code passes} times (0 or less: until cancelled) to whoever the supplier names
     * at each step, at their own position. Cancel the returned task to stop it.
     */
    public BukkitTask play(Plugin plugin, Supplier<? extends Collection<Player>> listeners, int passes, float volume) {
        return new BukkitRunnable() {
            int tick, index;
            Collection<Player> heard = List.of();

            @Override public void run() {
                if (steps == 0) { cancel(); return; }
                int pass = tick / (steps * ticksPerStep);
                if (passes > 0 && pass >= passes) { cancel(); return; }
                int inPass = tick % (steps * ticksPerStep);
                if (inPass == 0) index = 0;
                if (inPass % ticksPerStep == 0) {
                    int step = inPass / ticksPerStep;
                    if (step % 4 == 0) heard = listeners.get();
                    while (index < notes.size() && notes.get(index).step() == step) {
                        Note n = notes.get(index++);
                        for (Player p : heard) if (p.isOnline()) p.playSound(p.getLocation(), n.sound(), SoundCategory.RECORDS, volume * n.gain(), n.pitch());
                    }
                }
                tick++;
            }
        }.runTaskTimer(plugin, 1, 1);
    }
}
