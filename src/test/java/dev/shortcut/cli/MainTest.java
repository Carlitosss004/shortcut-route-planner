package dev.shortcut.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MainTest {
    private record Result(int code, String out, String err) {}

    private static Result run(String... args) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int code = Main.run(args, new PrintStream(out), new PrintStream(err));
        return new Result(code, out.toString(), err.toString());
    }

    @Test
    void generateBuildRoute(@TempDir Path dir) {
        String map = dir.resolve("town").toString();
        assertEquals(0, run("generate", "--out", map, "--width", "20", "--height", "20").code());
        assertEquals(0, run("build", "--map", map).code());
        Result route = run("route", "--map", map, "--from", "0", "--to", "200");
        assertEquals(0, route.code(), route.err());
        assertTrue(route.out().contains("travel time"), route.out());
    }

    @Test
    void visualizeAndBenchRun(@TempDir Path dir) throws IOException {
        Path svg = dir.resolve("a.svg");
        assertEquals(0, run("visualize", "--out", svg.toString(), "--width", "25").code());
        assertTrue(Files.readString(svg).endsWith("</svg>\n"));
        Result bench = run("bench", "--width", "20", "--height", "20", "--queries", "20");
        assertTrue(bench.out().contains("identical distances"), bench.err());
    }

    @Test
    void reportsUsageErrors() {
        assertEquals(2, run().code());
        assertEquals(2, run("fly").code());
        assertEquals(2, run("build").code());
        assertEquals(2, run("bench", "--widht", "5").code());
        assertEquals(2, run("bench", "--queries", "x").code());
        assertEquals(1, run("build", "--map", "/nonexistent/map").code());
    }
}
