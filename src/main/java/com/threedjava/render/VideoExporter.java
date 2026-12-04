package com.threedjava.render;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** MP4 export via ffmpeg (S32). Falls back to PNG sequence if ffmpeg unavailable. */
public final class VideoExporter {

    private VideoExporter() { }

    public static boolean ffmpegAvailable() {
        try {
            Process p = new ProcessBuilder("ffmpeg", "-version").redirectErrorStream(true).start();
            p.getInputStream().readAllBytes();
            return p.waitFor() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    public static void exportMp4(Path pngDir, String pattern, int fps, Path outMp4) throws IOException, InterruptedException {
        List<String> cmd = new ArrayList<>();
        cmd.add("ffmpeg"); cmd.add("-y");
        cmd.add("-framerate"); cmd.add(String.valueOf(Math.max(1, fps)));
        cmd.add("-i"); cmd.add(pngDir.resolve(pattern).toString());
        cmd.add("-c:v"); cmd.add("libx264");
        cmd.add("-pix_fmt"); cmd.add("yuv420p");
        cmd.add(outMp4.toString());
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        byte[] out = p.getInputStream().readAllBytes();
        int code = p.waitFor();
        if (code != 0) throw new IOException("ffmpeg failed (" + code + "): " + new String(out, java.nio.charset.StandardCharsets.UTF_8));
    }
}
