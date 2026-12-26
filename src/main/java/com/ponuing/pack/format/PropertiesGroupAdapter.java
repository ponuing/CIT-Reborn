package com.ponuing.pack.format;

import net.minecraft.util.Identifier;
import net.minecraft.util.InvalidIdentifierException;

import java.io.*;
import java.nio.charset.StandardCharsets;

public class PropertiesGroupAdapter extends PropertyGroup {
    public static final String EXTENSION = ".properties";

    protected PropertiesGroupAdapter(String packName, Identifier identifier) {
        super(packName, identifier);
    }

    @Override
    public String getExtension() {
        return EXTENSION;
    }

    @Override
    public PropertyGroup load(String packName, Identifier identifier, InputStream is) throws IOException, InvalidIdentifierException {
        boolean resewn = identifier.getPath().startsWith("citresewn/");
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            int linePos = 0, multilineSkip = 0;
            while ((line = reader.readLine()) != null) {
                linePos++;
                if (linePos == 1 && line.startsWith("\uFEFF"))
                    line = line.substring(1);
                line = line.stripLeading();
                if (line.isEmpty() || line.startsWith("#") || line.startsWith("!"))
                    continue;

                while (isContinuation(line)) {
                    String nextLine = reader.readLine();
                    linePos++;
                    multilineSkip++;
                    if (nextLine == null)
                        nextLine = "";
                    nextLine = nextLine.stripLeading();

                    if (resewn && (nextLine.startsWith("#") || nextLine.startsWith("!")))
                        continue;

                    // Only CIT Resewn preserves line breaks in continued values.
                    line = line.substring(0, line.length() - 1) + (resewn ? "\\n" : "") + nextLine;
                }

                line = trimUnescapedEnd(line);

                StringBuilder builder = new StringBuilder();

                String key = null, keyMetadata = null;
                final boolean checkColonSeparator = !line.contains("=");

                for (int i = 0; i < line.length(); i++) {
                    char c = line.charAt(i);

                    if (c == '\\') { // escape
                        if (i + 1 == line.length())
                            throw new IOException("Incomplete escape in line " + linePos);
                        c = switch (c = line.charAt(++i)) {
                            case 'n' -> '\n';
                            case 'r' -> '\r';
                            case 'f' -> '\f';
                            case 't' -> '\t';
                            case 'u' -> {
                                try {
                                    i += 4;
                                    yield (char) Integer.parseInt(line.substring(i - 3, i + 1), 16);
                                } catch (IndexOutOfBoundsException | NumberFormatException e) {
                                    throw new IOException("Malformed Unicode escape in line " + linePos, e);
                                }
                            }

                            default -> c;
                        };

                    } else if (key == null && (c == '=' || Character.isWhitespace(c)
                            || c == ':' && (checkColonSeparator || i + 1 < line.length() && Character.isWhitespace(line.charAt(i + 1))))) {
                        key = builder.toString().stripTrailing();
                        int metadataIndex = key.indexOf('.');
                        if (metadataIndex >= 0) {
                            keyMetadata = key.substring(metadataIndex + 1);
                            key = key.substring(0, metadataIndex);
                        }

                        builder = new StringBuilder();
                        i = skipWhitespace(line, i + 1);
                        if (Character.isWhitespace(c) && i < line.length() && (line.charAt(i) == '=' || line.charAt(i) == ':'))
                            i = skipWhitespace(line, i + 1);
                        i--;
                        continue;
                    }

                    builder.append(c);
                }

                if (key == null)
                    throw new IOException("Missing separator in line " + linePos);

                int pos = linePos - multilineSkip;
                multilineSkip = 0;
                this.put(pos, packName, identifier, key, keyMetadata, PropertySeparator.EQUALS, builder.toString());
            }
        }
        return this;
    }

    private static int skipWhitespace(String line, int index) {
        while (index < line.length() && Character.isWhitespace(line.charAt(index)))
            index++;
        return index;
    }

    private static String trimUnescapedEnd(String line) {
        int end = line.length();
        while (end > 0 && Character.isWhitespace(line.charAt(end - 1))) {
            int i = end - 1;
            while (i > 0 && line.charAt(i - 1) == '\\')
                i--;
            if ((end - 1 - i) % 2 == 1)
                break;
            end--;
        }
        return line.substring(0, end);
    }

    private static boolean isContinuation(String line) {
        int i = line.length();
        while (i > 0 && line.charAt(i - 1) == '\\')
            i--;
        return (line.length() - i) % 2 == 1;
    }
}
