package android.os;

import java.io.File;

public class Environment {
    public static final String MEDIA_MOUNTED = "mounted";

    public static File getExternalStorageDirectory() {
        File folder = new File(System.getProperty("ftcsim.data", "."), "sdcard");
        folder.mkdirs();
        return folder;
    }

    public static String getExternalStorageState() { return MEDIA_MOUNTED; }
}
