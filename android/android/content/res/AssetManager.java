package android.content.res;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

public class AssetManager {
    private static File find(String path) {
        File file = new File(path);
        for (String folder : System.getProperty("sim.assets", ".").split(File.pathSeparator)) {
            file = new File(folder, path);
            if (file.exists()) break;
        }
        return file;
    }

    public InputStream open(String path) throws IOException { return new FileInputStream(find(path)); }

    public String[] list(String path) throws IOException {
        String[] names = find(path).list();
        return names == null ? new String[0] : names;
    }
}
