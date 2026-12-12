package com.example.app.product;

import com.example.app.common.InvalidFieldException;
import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;

/**
 * The product master as CSV: a header line {@code sku,name,price,active}, then one product per
 * line. What the export writes, the import reads back unchanged.
 *
 * <ul>
 *   <li>Written as UTF-8 with a byte order mark, which Excel needs to read it as UTF-8.
 *   <li>Read as UTF-8 (with or without the mark), or as Shift_JIS (Windows-31J) when it is not
 *       valid UTF-8: what Excel in Japanese saves as "CSV (Comma delimited)".
 *   <li>A cell that a spreadsheet would run as a formula ({@code =}, {@code +}, {@code -},
 *       {@code @}, tab, carriage return) is written with a leading {@code '} (CSV injection), and
 *       that {@code '} is taken off again on import.
 * </ul>
 */
final class ProductCsv {

  static final List<String> HEADER = List.of("sku", "name", "price", "active");

  /** One import is one transaction; larger catalogs are split into several files. */
  static final int MAX_ROWS = 5000;

  private static final String FILE = "file";
  private static final char BOM = '﻿';
  private static final Charset WINDOWS_31J = Charset.forName("windows-31j");
  private static final String FORMULA_START = "=+-@\t\r";

  private static final CSVFormat WRITE =
      CSVFormat.RFC4180.builder().setRecordSeparator("\r\n").get();
  private static final CSVFormat READ =
      CSVFormat.RFC4180
          .builder()
          .setHeader()
          .setSkipHeaderRecord(true)
          .setIgnoreEmptyLines(true)
          .get();

  private ProductCsv() {}

  /**
   * One data line as typed; the service checks the values.
   *
   * @param line the spreadsheet row: the header is row 1
   */
  record Row(long line, String sku, String name, String price, String active) {}

  static void write(Writer out, Iterable<Product> products) throws IOException {
    out.write(BOM);
    CSVPrinter printer = new CSVPrinter(out, WRITE);
    printer.printRecord(HEADER);
    for (Product product : products) {
      printer.printRecord(
          guard(product.sku()), guard(product.name()), product.price(), product.active());
    }
    printer.flush();
  }

  /** Every data line; 400 (field {@code file}) when the file as a whole cannot be used. */
  static List<Row> read(byte[] content) {
    String text = decode(content);
    if (!text.isEmpty() && text.charAt(0) == BOM) {
      text = text.substring(1);
    }
    if (text.isBlank()) {
      throw new InvalidFieldException(FILE, "error.file.empty");
    }
    try (CSVParser parser = CSVParser.parse(new StringReader(text), READ)) {
      if (!parser.getHeaderNames().containsAll(HEADER)) {
        throw new InvalidFieldException(FILE, "error.csv.header", String.join(",", HEADER));
      }
      List<Row> rows = new ArrayList<>();
      for (CSVRecord record : parser) {
        if (rows.size() == MAX_ROWS) {
          throw new InvalidFieldException(FILE, "error.csv.tooManyRows", MAX_ROWS);
        }
        rows.add(
            new Row(
                record.getRecordNumber() + 1,
                cell(record, "sku"),
                cell(record, "name"),
                cell(record, "price"),
                cell(record, "active")));
      }
      if (rows.isEmpty()) {
        throw new InvalidFieldException(FILE, "error.file.empty");
      }
      return rows;
    } catch (IOException | UncheckedIOException | IllegalArgumentException e) {
      // A quote that never closes, the same header twice, ...
      throw new InvalidFieldException(FILE, "error.csv.unreadable");
    }
  }

  private static String decode(byte[] content) {
    for (Charset charset : List.of(StandardCharsets.UTF_8, WINDOWS_31J)) {
      try {
        return charset
            .newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(content))
            .toString();
      } catch (CharacterCodingException e) {
        // Try the next one.
      }
    }
    throw new InvalidFieldException(FILE, "error.csv.encoding");
  }

  /** A short line (fewer cells than the header) leaves the rest empty. */
  private static String cell(CSVRecord record, String column) {
    return record.isSet(column) ? unguard(record.get(column)) : "";
  }

  private static String guard(String cell) {
    return startsLikeFormula(cell) ? "'" + cell : cell;
  }

  private static String unguard(String cell) {
    return cell.startsWith("'") && startsLikeFormula(cell.substring(1)) ? cell.substring(1) : cell;
  }

  private static boolean startsLikeFormula(String cell) {
    return !cell.isEmpty() && FORMULA_START.indexOf(cell.charAt(0)) >= 0;
  }
}
