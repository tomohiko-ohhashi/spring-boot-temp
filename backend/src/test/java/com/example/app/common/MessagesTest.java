package com.example.app.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.MessageFormat;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Keeps {@code messages.properties} and {@code messages_ja.properties} in step with each other and
 * with the code: a missing translation, a key the code uses but nobody wrote, or a message that
 * MessageFormat cannot read fails here rather than in front of a user.
 */
class MessagesTest {

  /** "error.x" / "mail.x" / ... string literals in Java code, and {validation.x} annotations. */
  private static final Pattern JAVA_KEY =
      Pattern.compile("\"\\{?((?:error|mail|notice|duration|validation)\\.[A-Za-z0-9.]+)\\}?\"");

  /** {@code SecurityNotices.send(user, "name")}: notice.name.title and notice.name.body. */
  private static final Pattern NOTICE = Pattern.compile("notices\\.send\\(\\s*\\w+,\\s*\"(\\w+)\"");

  /** {@code #{key}} and {@code #{key(...)}} in the email templates. */
  private static final Pattern TEMPLATE_KEY = Pattern.compile("#\\{([A-Za-z0-9.]+)");

  @Test
  void everyLanguageHasTheSameKeys() throws IOException {
    assertThat(load("messages_ja.properties").stringPropertyNames())
        .containsExactlyInAnyOrderElementsOf(load("messages.properties").stringPropertyNames());
  }

  @Test
  void everyMessageIsReadableByMessageFormat() throws IOException {
    for (String file : Set.of("messages.properties", "messages_ja.properties")) {
      Properties messages = load(file);
      for (String key : messages.stringPropertyNames()) {
        String formatted =
            new MessageFormat(messages.getProperty(key), Locale.ROOT)
                .format(new Object[] {2, "b", "c"});
        assertThat(formatted).as(file + " " + key).doesNotContain("{0", "{1");
      }
    }
  }

  @Test
  void everyKeyTheCodeUsesExists() throws IOException {
    Set<String> used = new TreeSet<>();
    try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
      for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
        String source = Files.readString(file);
        find(JAVA_KEY, source, used);
        Matcher notice = NOTICE.matcher(source);
        while (notice.find()) {
          used.add("notice." + notice.group(1) + ".title");
          used.add("notice." + notice.group(1) + ".body");
        }
      }
    }
    try (Stream<Path> files = Files.walk(Path.of("src/main/resources/templates"))) {
      for (Path file : files.filter(Files::isRegularFile).toList()) {
        find(TEMPLATE_KEY, Files.readString(file), used);
      }
    }

    assertThat(used).hasSizeGreaterThan(50);
    assertThat(load("messages.properties").stringPropertyNames()).containsAll(used);
  }

  private static void find(Pattern pattern, String text, Set<String> into) {
    Matcher matcher = pattern.matcher(text);
    while (matcher.find()) {
      into.add(matcher.group(1));
    }
  }

  private static Properties load(String name) throws IOException {
    Properties properties = new Properties();
    try (InputStream in = MessagesTest.class.getClassLoader().getResourceAsStream(name)) {
      assertThat(in).as(name).isNotNull();
      properties.load(new InputStreamReader(in, StandardCharsets.UTF_8));
    }
    return properties;
  }
}
