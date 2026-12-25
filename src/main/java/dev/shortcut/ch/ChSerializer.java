package dev.shortcut.ch;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.CRC32;
import java.util.zip.CheckedInputStream;
import java.util.zip.CheckedOutputStream;

/** Versioned binary format for a hierarchy, protected by a trailing CRC-32. */
public final class ChSerializer {
    private static final int MAGIC = 0x53434831; // "SCH1"

    private ChSerializer() {}

    public static void write(ContractionHierarchy ch, OutputStream target) throws IOException {
        CRC32 crc = new CRC32();
        DataOutputStream body = new DataOutputStream(
                new CheckedOutputStream(new BufferedOutputStream(target), crc));
        body.writeInt(MAGIC);
        writeInts(body, ch.ranks());
        for (ContractionHierarchy.Side side : new ContractionHierarchy.Side[] {ch.up(), ch.down()}) {
            writeInts(body, side.first());
            writeInts(body, side.head());
            writeInts(body, side.weight());
            writeInts(body, side.middle());
        }
        body.writeInt((int) crc.getValue());
        body.flush();
    }

    public static ContractionHierarchy read(InputStream source) throws IOException {
        CRC32 crc = new CRC32();
        DataInputStream body = new DataInputStream(
                new CheckedInputStream(new BufferedInputStream(source), crc));
        if (body.readInt() != MAGIC) {
            throw new IOException("not a shortcut hierarchy file");
        }
        int[] rank = readInts(body);
        ContractionHierarchy.Side up = readSide(body);
        ContractionHierarchy.Side down = readSide(body);
        int expected = (int) crc.getValue();
        if (body.readInt() != expected) {
            throw new IOException("checksum mismatch: the file is corrupt");
        }
        return new ContractionHierarchy(rank, up, down);
    }

    private static ContractionHierarchy.Side readSide(DataInputStream in) throws IOException {
        return new ContractionHierarchy.Side(readInts(in), readInts(in), readInts(in), readInts(in));
    }

    private static void writeInts(DataOutputStream out, int[] values) throws IOException {
        out.writeInt(values.length);
        for (int v : values) {
            out.writeInt(v);
        }
    }

    private static int[] readInts(DataInputStream in) throws IOException {
        int length = in.readInt();
        if (length < 0 || length > 100_000_000) {
            throw new IOException("implausible array length " + length);
        }
        // Grow while reading so a corrupt length cannot force a huge allocation up front.
        int[] values = new int[Math.min(length, 1 << 16)];
        for (int i = 0; i < length; i++) {
            if (i == values.length) {
                values = java.util.Arrays.copyOf(values, (int) Math.min(length, 2L * i));
            }
            values[i] = in.readInt();
        }
        return values;
    }
}
