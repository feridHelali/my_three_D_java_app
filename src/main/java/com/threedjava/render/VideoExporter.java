package com.threedjava.render;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** MP4 export via ffmpeg (S32). Falls back to PNG sequence if ffmpeg unavailable. */
public final class VideoExporter {

    private VideoExporter() { }

    public static String ffmpegCommand() {
        // prefer bundled ffmpeg (embedded in app) then PATH
        String jarDir = "";
        try {
            java.net.URL loc = VideoExporter.class.getProtectionDomain().getCodeSource().getLocation();
            if (loc != null) jarDir = new java.io.File(loc.toURI()).getParent();
        } catch (Exception ignored) { }
        String[] candidates = {
            "tools/ffmpeg",
            "./tools/ffmpeg",
            jarDir + "/tools/ffmpeg",
            jarDir + "/ffmpeg",
            "ffmpeg"
        };
        for (String c : candidates) {
            try {
                java.io.File f = new java.io.File(c);
                String cmd = f.exists() ? f.getAbsolutePath() : c;
                Process p = new ProcessBuilder(cmd, "-version").redirectErrorStream(true).start();
                p.getInputStream().readAllBytes();
                if (p.waitFor() == 0) return cmd;
            } catch (Exception ignored) { }
        }
        return "ffmpeg";
    }

    public static boolean ffmpegAvailable() {
        try {
            String cmd = ffmpegCommand();
            Process p = new ProcessBuilder(cmd, "-version").redirectErrorStream(true).start();
            p.getInputStream().readAllBytes();
            return p.waitFor() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    public static void exportMp4(Path pngDir, String pattern, int fps, Path outMp4) throws IOException, InterruptedException {
        if (outMp4.getParent() != null) java.nio.file.Files.createDirectories(outMp4.getParent());
        List<String> cmd = new ArrayList<>();
        cmd.add(ffmpegCommand()); cmd.add("-y");
        cmd.add("-framerate"); cmd.add(String.valueOf(Math.max(1, fps)));
        cmd.add("-i"); cmd.add(pngDir.resolve(pattern).toString());
        cmd.add("-c:v"); cmd.add("libx264");
        cmd.add("-pix_fmt"); cmd.add("yuv420p");
        cmd.add(outMp4.toString());
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        byte[] out = p.getInputStream().readAllBytes();
        int code = p.waitFor();
        if (code != 0) {
            String msg = new String(out, java.nio.charset.StandardCharsets.UTF_8);
            // keep tail (actual error) not the whole banner
            if (msg.length() > 2000) msg = msg.substring(msg.length() - 2000);
            throw new IOException("ffmpeg failed (exit " + code + "). Command: " + String.join(" ", cmd) + "\n\n" + msg.trim());
        }
    }
}
