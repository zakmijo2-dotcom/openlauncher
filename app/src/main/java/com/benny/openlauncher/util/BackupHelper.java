package com.benny.openlauncher.util;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.widget.Toast;

import com.benny.openlauncher.R;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

public class BackupHelper {
    public static void backupConfig(Context context, String file) {
        PackageManager packageManager = context.getPackageManager();
        try {
            PackageInfo p = packageManager.getPackageInfo(context.getPackageName(), 0);
            String dataDir = p.applicationInfo.dataDir;

            File outFile = new File(file);
            File parent = outFile.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            try (ZipOutputStream zos = new ZipOutputStream(
                    new BufferedOutputStream(new FileOutputStream(outFile)))) {
                addFileToZip(zos, dataDir + "/databases/home.db", "home.db");
                addFileToZip(zos, dataDir + "/shared_prefs/app.xml", "app.xml");
                zos.flush();
            }
            // toast only after the zip is fully written and closed
            Toast.makeText(context, R.string.toast_backup_success, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(context, R.string.toast_backup_error, Toast.LENGTH_SHORT).show();
        }
    }

    public static void restoreConfig(Context context, String file) {
        PackageManager packageManager = context.getPackageManager();
        try {
            PackageInfo p = packageManager.getPackageInfo(context.getPackageName(), 0);
            String dataDir = p.applicationInfo.dataDir;

            extractFileFromZip(file, dataDir + "/databases/home.db", "home.db");
            extractFileFromZip(file, dataDir + "/shared_prefs/app.xml", "app.xml");
            Toast.makeText(context, R.string.toast_backup_success, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(context, R.string.toast_backup_error, Toast.LENGTH_SHORT).show();
        }
    }

    public static void addFileToZip(ZipOutputStream outZip, String file, String name) throws Exception {
        byte[] data = new byte[Definitions.BUFFER_SIZE];
        try (BufferedInputStream inputStream = new BufferedInputStream(
                new FileInputStream(file), Definitions.BUFFER_SIZE)) {
            outZip.putNextEntry(new ZipEntry(name));
            int count;
            while ((count = inputStream.read(data, 0, Definitions.BUFFER_SIZE)) != -1) {
                outZip.write(data, 0, count);
            }
            outZip.closeEntry();
        }
    }

    public static boolean extractFileFromZip(String filePath, String file, String name) throws Exception {
        File destFile = new File(file);
        File parent = destFile.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        // Zip-Slip guard: the destination must stay inside its parent directory,
        // and the entry name must not traverse out of it either
        String parentPath = parent != null ? parent.getCanonicalPath() : new File(".").getCanonicalPath();
        String destPath = destFile.getCanonicalPath();
        if (!destPath.startsWith(parentPath + File.separator)) {
            throw new IOException("Blocked zip entry outside target dir: " + name);
        }
        String entryPath = new File(parent, name).getCanonicalPath();
        if (!entryPath.startsWith(parentPath + File.separator)) {
            throw new IOException("Blocked zip entry outside target dir: " + name);
        }

        byte[] data = new byte[Definitions.BUFFER_SIZE];
        boolean found = false;
        try (ZipInputStream inZip = new ZipInputStream(
                new BufferedInputStream(new FileInputStream(filePath)))) {
            ZipEntry ze;
            while ((ze = inZip.getNextEntry()) != null) {
                if (ze.getName().equals(name)) {
                    found = true;
                    // delete old file first
                    if (destFile.exists() && !destFile.delete()) {
                        throw new Exception("Could not delete " + file);
                    }
                    try (FileOutputStream outFile = new FileOutputStream(destFile)) {
                        int count;
                        while ((count = inZip.read(data)) != -1) {
                            outFile.write(data, 0, count);
                        }
                        outFile.flush();
                    }
                    inZip.closeEntry();
                }
            }
        }
        return found;
    }
}
