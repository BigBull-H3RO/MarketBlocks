package de.bigbull.marketblocks.core.config.toml;

import de.bigbull.marketblocks.Constants;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

public class TomlConfigSpec {
    private final List<TomlConfigValue<?>> values;
    private final Map<String, List<TomlConfigValue<?>>> valuesByCategory;

    public TomlConfigSpec(List<TomlConfigValue<?>> values) {
        this.values = Collections.unmodifiableList(new ArrayList<>(values));
        Map<String, List<TomlConfigValue<?>>> map = new LinkedHashMap<>();
        for (TomlConfigValue<?> val : values) {
            map.computeIfAbsent(val.getCategory(), k -> new ArrayList<>()).add(val);
        }
        this.valuesByCategory = map;
    }

    public synchronized void load(Path file) {
        load(file, true);
    }

    public synchronized void load(Path file, boolean saveAfterLoad) {
        for (TomlConfigValue<?> val : values) {
            val.resetToDefault();
        }

        if (!Files.exists(file)) {
            if (saveAfterLoad) {
                save(file);
            }
            return;
        }

        Map<String, String> parsedEntries = new HashMap<>();
        String currentSection = "";

        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = stripInlineComment(line);
                if (line.isEmpty()) {
                    continue;
                }

                if (line.startsWith("[") && line.endsWith("]")) {
                    String sec = line.substring(1, line.length() - 1).trim();
                    if (sec.startsWith("\"") && sec.endsWith("\"") && sec.length() >= 2) {
                        sec = sec.substring(1, sec.length() - 1);
                    }
                    currentSection = sec;
                    continue;
                }

                int eqIdx = line.indexOf('=');
                if (eqIdx != -1) {
                    String key = line.substring(0, eqIdx).trim();
                    String rawVal = line.substring(eqIdx + 1).trim();
                    String fullKey = currentSection.isEmpty() ? key : currentSection + "." + key;
                    parsedEntries.put(fullKey, rawVal);
                }
            }
        } catch (IOException e) {
            Constants.LOG.error("Failed to read config file {}", file, e);
            return;
        }

        for (TomlConfigValue<?> val : values) {
            String raw = parsedEntries.get(val.getFullKey());
            if (raw != null) {
                val.deserialize(raw);
            }
        }

        if (saveAfterLoad) {
            save(file);
        }
    }

    public synchronized void save(Path file) {
        try {
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }

            try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                boolean firstCategory = true;
                for (Map.Entry<String, List<TomlConfigValue<?>>> entry : valuesByCategory.entrySet()) {
                    String category = entry.getKey();
                    List<TomlConfigValue<?>> categoryValues = entry.getValue();

                    if (!firstCategory) {
                        writer.newLine();
                    }
                    firstCategory = false;

                    if (!category.isEmpty()) {
                        if (category.contains(" ")) {
                            writer.write("[\"" + category + "\"]");
                        } else {
                            writer.write("[" + category + "]");
                        }
                        writer.newLine();
                    }

                    for (TomlConfigValue<?> val : categoryValues) {
                        for (String comment : val.getComments()) {
                            writer.write("\t# " + comment);
                            writer.newLine();
                        }

                        if (val instanceof TomlConfigValue.IntValue intVal) {
                            writer.write("\t# Range: " + intVal.getMin() + " ~ " + intVal.getMax() + ", Default: " + intVal.getDefaultValue());
                            writer.newLine();
                        } else if (val instanceof TomlConfigValue.DoubleValue doubleVal) {
                            writer.write("\t# Range: " + doubleVal.getMin() + " ~ " + doubleVal.getMax() + ", Default: " + doubleVal.getDefaultValue());
                            writer.newLine();
                        } else if (val instanceof TomlConfigValue.EnumValue<?> enumVal) {
                            String allowed = Arrays.stream(enumVal.getAllowedValues())
                                    .map(Enum::name)
                                    .collect(Collectors.joining(", "));
                            writer.write("\t# Allowed: " + allowed + ", Default: " + enumVal.getDefaultValue());
                            writer.newLine();
                        } else {
                            writer.write("\t# Default: " + val.getDefaultValue());
                            writer.newLine();
                        }

                        writer.write("\t" + val.getKey() + " = " + val.serialize());
                        writer.newLine();
                        writer.newLine();
                    }
                }
            }
        } catch (IOException e) {
            Constants.LOG.error("Failed to save config file {}", file, e);
        }
    }

    private static String stripInlineComment(String value) {
        boolean inQuotes = false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\\' && inQuotes && i + 1 < value.length()) {
                i++;
                continue;
            }
            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (c == '#' && !inQuotes) {
                return value.substring(0, i).trim();
            }
        }
        return value.trim();
    }

    /**
     * Exports all current values in serialized TOML format for network sync.
     */
    public synchronized Map<String, String> exportValues() {
        Map<String, String> map = new LinkedHashMap<>();
        for (TomlConfigValue<?> val : values) {
            map.put(val.getFullKey(), val.serialize());
        }
        return map;
    }

    /**
     * Applies server-synchronized values in memory without writing to disk.
     */
    public synchronized void applyValues(Map<String, String> valuesMap) {
        if (valuesMap == null || valuesMap.isEmpty()) {
            return;
        }
        for (TomlConfigValue<?> val : values) {
            String raw = valuesMap.get(val.getFullKey());
            if (raw != null) {
                val.deserialize(raw);
            }
        }
    }
}
