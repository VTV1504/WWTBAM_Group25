import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;

/** Typesets whole fixed passages using a local desktop font. No font data is shipped. */
class PrepareLabels {
    static final int EM = 52;
    static final Path ASSETS = Path.of("app/src/main/assets");
    static final Path TARGET = ASSETS.resolve("lettering");
    static final Map<String,String> entries = new TreeMap<>();

    static void write(String phrase, boolean bold, int maxEm) throws Exception {
        if (phrase.length() < 2) return;
        Font font = new Font("Verdana", bold ? Font.BOLD : Font.PLAIN, EM);
        if (!font.getFamily().equalsIgnoreCase("Verdana")) throw new IllegalStateException("Verdana is required");
        var metrics = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
        var fm = metrics.getFontMetrics(font);
        List<String> lines = new ArrayList<>();
        String line = "";
        for (String word : phrase.split(" ")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && fm.stringWidth(candidate) > maxEm * EM) {
                lines.add(line);
                line = word;
            } else line = candidate;
        }
        lines.add(line);
        int w = 8 + lines.stream().mapToInt(fm::stringWidth).max().getAsInt();
        int step = 65;
        var picture = new BufferedImage(w, step * lines.size(), BufferedImage.TYPE_INT_ARGB);
        var g = picture.createGraphics();
        g.setColor(Color.WHITE);
        g.setFont(font);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int top = (step - fm.getAscent() - fm.getDescent())/2 + fm.getAscent();
        for (String row : lines) {
            g.drawString(row, (w - fm.stringWidth(row))/2, top);
            top += step;
        }
        metrics.dispose();
        g.dispose();
        String name = Integer.toHexString(phrase.hashCode()) + ".png";
        ImageIO.write(picture, "png", TARGET.resolve(name).toFile());
        entries.put(phrase, name);
    }

    public static void main(String[] args) throws Exception {
        Files.createDirectories(TARGET);
        for (String row : Files.readAllLines(ASSETS.resolve("questions.txt"))) {
            if (row.isBlank()) continue;
            String[] parts = row.split("\\|");
            write(parts[1], false, 27);
            for (int i=2; i<6; i++) write(parts[i], false, 13);
        }
        for (String line : Files.readAllLines(Path.of("tools/labels.txt"))) {
            if (!line.isBlank()) write(line.strip(), true, 40);
        }
        for (int i=1; i<=15; i++) {
            write("Question " + i + " / 15", true, 22);
            write("Question " + i + " of 15", true, 22);
            write("You walked away on question " + i, true, 38);
            write((i-1) + " of 15 correct", true, 38);
        }
        var index = new ArrayList<String>();
        entries.forEach((phrase,name) -> index.add(name + "\t" + phrase));
        Files.write(TARGET.resolve("index.txt"), index);
        System.out.println("Rendered " + entries.size() + " complete text images.");
    }
}
