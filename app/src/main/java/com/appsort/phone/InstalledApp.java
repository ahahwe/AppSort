package com.appsort.phone;

import android.app.usage.StorageStats;
import android.app.usage.StorageStatsManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Process;
import android.text.format.Formatter;
import java.io.File;
import java.text.DateFormat;
import java.util.Date;

final class InstalledApp {
    final String id, name, details;
    final long installed;
    final boolean locked, launchable;
    final ApplicationInfo info;
    final AppFolder folder;

    InstalledApp(Context context, PackageInfo pkg, boolean usageAllowed, boolean launchable) {
        PackageManager pm = context.getPackageManager();
        info = pkg.applicationInfo;
        id = pkg.packageName;
        name = info.loadLabel(pm).toString();
        folder = AppFolder.classify(name, info.category, (info.flags & ApplicationInfo.FLAG_IS_GAME) != 0);
        installed = pkg.firstInstallTime;
        locked = systemOrSelf(context, pkg);
        this.launchable = launchable;
        details = DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(installed))
                + "  ·  " + storage(context, usageAllowed);
    }

    static boolean systemOrSelf(Context context, PackageInfo pkg) {
        return pkg.packageName.equals(context.getPackageName())
                || (pkg.applicationInfo.flags & (ApplicationInfo.FLAG_SYSTEM
                | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0;
    }

    private String storage(Context context, boolean usageAllowed) {
        if (usageAllowed) {
            try {
                StorageStats stats = context.getSystemService(StorageStatsManager.class)
                        .queryStatsForPackage(info.storageUuid, id, Process.myUserHandle());
                return Formatter.formatShortFileSize(context, stats.getAppBytes() + stats.getDataBytes()) + " total";
            } catch (Exception ignored) { /* Some packages use inaccessible storage. */ }
        }
        long bytes = info.sourceDir == null ? 0 : new File(info.sourceDir).length();
        if (info.splitSourceDirs != null) {
            for (String path : info.splitSourceDirs) bytes += new File(path).length();
        }
        return bytes > 0 ? Formatter.formatShortFileSize(context, bytes) + " APK" : "Size unavailable";
    }
}
