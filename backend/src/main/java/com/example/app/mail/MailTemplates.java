package com.example.app.mail;

import com.example.app.common.Messages;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.context.ITemplateContext;
import org.thymeleaf.messageresolver.IMessageResolver;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

/**
 * Renders the emails in {@code src/main/resources/templates/mail}: {@code <name>.html} for the HTML
 * part and {@code <name>.txt} for the plain-text part. Values are escaped in the HTML, so a display
 * name such as {@code <b>} shows as typed.
 *
 * <p>The words are {@code #{mail....}} keys in {@code messages.properties}, in the recipient's
 * language. A missing key fails the rendering (and so the tests), rather than sending {@code
 * ??key??}.
 *
 * <p>Attributes are written {@code data-th-text} rather than {@code th:text}: the same to
 * Thymeleaf, and plain HTML to editors and inspections.
 *
 * <p>A plain Thymeleaf engine, not Spring MVC's view layer: this API renders JSON, and only emails
 * are templates.
 */
final class MailTemplates {

  private final TemplateEngine engine = new TemplateEngine();

  MailTemplates(Messages messages) {
    engine.addTemplateResolver(resolver(TemplateMode.HTML, "*.html", 1));
    engine.addTemplateResolver(resolver(TemplateMode.TEXT, "*.txt", 2));
    engine.setMessageResolver(new MessagesResolver(messages));
  }

  /** The HTML and the plain-text body of template {@code name}, in {@code locale}. */
  Rendered render(String name, Locale locale, Map<String, ?> model) {
    Context context = new Context(locale);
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

  /** {@code #{key(args)}} from the application's messages, in the template's locale. */
  private record MessagesResolver(Messages messages) implements IMessageResolver {

    @Override
    public String getName() {
      return "messages";
    }

    @Override
    public Integer getOrder() {
      return 0;
    }

    @Override
    public String resolveMessage(
        ITemplateContext context,
        @Nullable Class<?> origin,
        String key,
        Object @Nullable [] messageParameters) {
      return messages.get(
          context.getLocale(), key, messageParameters == null ? new Object[0] : messageParameters);
    }

    @Override
    public String createAbsentMessageRepresentation(
        ITemplateContext context,
        @Nullable Class<?> origin,
        String key,
        Object @Nullable [] messageParameters) {
      throw new IllegalStateException("No message " + key);
    }
  }
}
