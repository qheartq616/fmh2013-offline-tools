package com.sigames.fmh2013;

import java.io.*;
import java.util.zip.*;

final class LocalData {
    interface Source {
        InputStream open(String name) throws IOException;
        void progress(int count);
    }

    static synchronized void prepare(File root, Source source) throws IOException {
        File destination = new File(root, "fmh2013_data");
        if (new File(destination, "offline-43.ready").isFile() && valid(destination)) return;
        File staging = new File(root, "fmh43-stage");
        if (!staging.isDirectory() && !staging.mkdirs()) throw new IOException("无法创建数据目录");
        String prefix = staging.getCanonicalPath() + File.separator;
        byte[] buffer = new byte[65536];
        int count = 0;
        for (String archive : new String[]{"retina_pics.zip", "data.zip"}) {
            try (ZipInputStream input = new ZipInputStream(new BufferedInputStream(source.open(archive), 131072))) {
                ZipEntry entry;
                while ((entry = input.getNextEntry()) != null) {
                    File target = new File(staging, entry.getName());
                    if (!target.getCanonicalPath().startsWith(prefix)) throw new IOException("资源路径异常");
                    if (!entry.isDirectory()) {
                        File parent = target.getParentFile();
                        if (!parent.isDirectory() && !parent.mkdirs()) throw new IOException("无法创建资源目录");
                        try (OutputStream output = new BufferedOutputStream(new FileOutputStream(target))) {
                            int length;
                            while ((length = input.read(buffer)) != -1) output.write(buffer, 0, length);
                        }
                    }
                    input.closeEntry();
                    if (++count % 50 == 0) source.progress(count);
                }
            }
        }
        if (count != 6574 || !valid(staging)) throw new IOException("游戏资源不完整");
        for (String marker : new String[]{".nomedia", "update2.txt", "retina_installed.txt", "offline-43.ready"}) {
            File file = new File(staging, marker);
            if (!file.isFile() && !file.createNewFile()) throw new IOException("无法记录安装状态");
        }
        if (destination.exists()) throw new IOException("检测到已有数据，为保护存档未覆盖");
        if (!staging.renameTo(destination)) throw new IOException("无法完成资源安装");
    }

    private static boolean valid(File dir) {
        return new File(dir, "data/languages/psp_language.ldb").length() > 0 &&
               new File(dir, "data/database/australia/players.dat").length() > 0 &&
               new File(dir, "data/fmhi_retina_skin/fonts/fmh_std.otf").length() > 0;
    }
}
