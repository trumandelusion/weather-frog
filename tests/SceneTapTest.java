import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;

/** Run on a test emulator showing the top of Today, with weather effects paused. */
public final class SceneTapTest {
    private static byte[] adb(String... command) throws Exception {
        String[] args = new String[command.length + 1];
        args[0] = "adb";
        System.arraycopy(command, 0, args, 1, command.length);
        Process process = new ProcessBuilder(args).redirectError(ProcessBuilder.Redirect.INHERIT).start();
        byte[] output = process.getInputStream().readAllBytes();
        if (process.waitFor() != 0) throw new AssertionError("ADB failed");
        return output;
    }

    private static int[] pixels(int x, int y, int width, int height) throws Exception {
        BufferedImage screenshot = ImageIO.read(new ByteArrayInputStream(
                adb("exec-out", "screencap", "-p")));
        return screenshot.getRGB(x, y, width, height, null, 0, width);
    }

    public static void main(String[] args) throws Exception {
        String serial = System.getenv("ANDROID_SERIAL");
        if (serial == null || !serial.matches("emulator-[0-9]+"))
            throw new IllegalArgumentException("Set ANDROID_SERIAL to a test emulator.");
        String xml = new String(adb("exec-out", "uiautomator", "dump", "/dev/tty"),
                StandardCharsets.UTF_8);
        Matcher view = Pattern.compile("<node [^>]*Feels like[^>]*>").matcher(xml);
        if (!view.find() || !view.group().contains("package=\"app.weatherfrog\""))
            throw new AssertionError("Open Today and wait for the current forecast.");
        if (!view.group().contains(" clickable=\"false\"") || view.group().contains("Tap to"))
            throw new AssertionError("The scene advertises a tap action.");
        Matcher bounds = Pattern.compile("bounds=\"\\[(\\d+),(\\d+)\\]\\[(\\d+),(\\d+)\\]\"")
                .matcher(view.group());
        if (!bounds.find()) throw new AssertionError("No forecast bounds");
        int x = Integer.parseInt(bounds.group(1)), y = Integer.parseInt(bounds.group(2));
        int width = Integer.parseInt(bounds.group(3)) - x;
        int height = Integer.parseInt(bounds.group(4)) - y;
        int[] before = pixels(x, y, width, height);
        for (int quarter = 1; quarter <= 3; quarter++) {
            adb("shell", "input", "tap", Integer.toString(x + width * quarter / 4),
                    Integer.toString(y + height * quarter / 4));
            Thread.sleep(250);
            if (!Arrays.equals(before, pixels(x, y, width, height)))
                throw new AssertionError("Forecast changed after tap " + quarter
                        + ". Check that animations are paused and the forecast is stable.");
        }
        System.out.printf("No tap action or pixel changes in the %d x %d forecast.%n", width, height);
    }
}
