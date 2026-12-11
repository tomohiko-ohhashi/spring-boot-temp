package com.example.app.mail;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

/**
 * Renders the emails in {@code src/main/resources/templates/mail}: {@code <name>.html} for the HTML
 * part and {@code <name>.txt} for the plain-text part. Values are escaped in the HTML, so a display
 * name such as {@code <b>} shows as typed.
 *
 * <p>Attributes are written {@code data-th-text} rather than {@code th:text}: the same to
 * Thymeleaf, and plain HTML to editors and inspections.
 *
 * <p>A plain Thymeleaf engine, not Spring MVC's view layer: this API renders JSON, and only emails
 * are templates.
 */
final class MailTemplates {

  private final TemplateEngine engine = new TemplateEngine();

  MailTemplates() {
    engine.addTemplateResolver(resolver(TemplateMode.HTML, "*.html", 1));
    engine.addTemplateResolver(resolver(TemplateMode.TEXT, "*.txt", 2));
  }

  /** The HTML and the plain-text body of template {@code name}. Emails are in English for now. */
  Rendered render(String name, Map<String, ?> model) {
    Context context = new Context(Locale.ENGLISH);
    model.forEach(context::setVariable);
    return new Rendered(
        engine.process("mail/" + name + ".html", context),
        engine.process("mail/" + name + ".txt", context));
  }

  private static ClassLoaderTemplateResolver resolver(
      TemplateMode mode, String pattern, int order) {
    ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
    resolver.setPrefix("templates/");
    resolver.setTemplateMode(mode);
    resolver.setResolvablePatterns(Set.of(pattern));
    resolver.setCharacterEncoding("UTF-8");
    resolver.setCheckExistence(true);
    resolver.setOrder(order);
    return resolver;
  }

  record Rendered(String html, String text) {}
}
