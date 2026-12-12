package com.example.app.note;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.app.TestcontainersConfiguration;
import com.example.app.common.LikePatterns;
import com.example.app.user.Role;
import com.example.app.user.UserMapper;
import java.util.List;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * MyBatis slice test: only the mappers, Flyway and a real PostgreSQL. Each test runs in a
 * transaction that is rolled back.
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class NoteMapperTest {

  @Autowired NoteMapper notes;
  @Autowired UserMapper users;
  @Autowired DataSource dataSource;

  UUID ownerId;

  @BeforeEach
  void setUp() {
    ownerId =
        users
            .insert("mapper-" + UUID.randomUUID() + "@example.com", "M", "{noop}x", Role.USER, "en")
            .id();
  }

  @Test
  void insertReturnsTheStoredRowWithDatabaseDefaults() {
    Note note = notes.insert(ownerId, "title", "body");
    assertThat(note.id()).isNotNull();
    assertThat(note.id().version()).isEqualTo(7); // uuidv7() from PostgreSQL 18
    assertThat(note.createdAt()).isNotNull();
    assertThat(note.version()).isZero();
  }

  @Test
  void updateChecksTheVersion() {
    Note note = notes.insert(ownerId, "title", "body");

    assertThat(notes.update(note.id(), ownerId, "v1", "b", 0))
        .get()
        .extracting(Note::version)
        .isEqualTo(1L);
    assertThat(notes.update(note.id(), ownerId, "stale", "b", 0)).isEmpty();
  }

  @Test
  void otherOwnersSeeNothing() {
    Note note = notes.insert(ownerId, "title", "body");
    UUID stranger = UUID.randomUUID();

    assertThat(notes.findByIdAndOwner(note.id(), stranger)).isEmpty();
    assertThat(notes.update(note.id(), stranger, "x", "x", 0)).isEmpty();
    assertThat(notes.delete(note.id(), stranger)).isZero();
    assertThat(notes.findPageByOwner(stranger, null, null, null, null, 10)).isEmpty();
  }

  @Test
  void pagesAreNewestFirst() {
    notes.insert(ownerId, "first", "");
    Note second = notes.insert(ownerId, "second", "");
    notes.update(second.id(), ownerId, "second (edited)", "", 0);

    List<Note> firstPage = notes.findPageByOwner(ownerId, null, null, null, null, 1);
    assertThat(firstPage).extracting(Note::title).containsExactly("second (edited)");

    Note last = firstPage.getLast();
    assertThat(notes.findPageByOwner(ownerId, null, null, last.updatedAt(), last.id(), 10))
        .extracting(Note::title)
        .containsExactly("first");
  }

  @Test
  void searchFindsWordsAnywhereAndTitlesWithATypo() {
    notes.insert(ownerId, "Meeting notes", "agenda for Monday");
    notes.insert(ownerId, "Groceries", "milk and eggs");
    notes.insert(ownerId, "見積もりの依頼", "来週までに返事");

    assertThat(search("EGGS")).containsExactly("Groceries");
    assertThat(search("meting")).containsExactly("Meeting notes");
    assertThat(search("見積")).containsExactly("見積もりの依頼");
    assertThat(search("来週")).containsExactly("見積もりの依頼");
    // LIKE's wildcards are taken literally.
    assertThat(search("%")).isEmpty();
    assertThat(notes.findPageByOwner(UUID.randomUUID(), "eggs", "eggs", null, null, 10)).isEmpty();
  }

  /** Without the pg_trgm indexes, a search would read every note of the table. */
  @Test
  void searchUsesTheTrigramIndexes() {
    JdbcTemplate jdbc = new JdbcTemplate(dataSource);
    // The table is tiny, so PostgreSQL would rather scan it; ask it to show the index plan.
    jdbc.execute("SET LOCAL enable_seqscan = off");
    String plan =
        String.join(
            "\n",
            jdbc.queryForList(
                "EXPLAIN SELECT id FROM notes WHERE title ILIKE '%egg%' OR body ILIKE '%egg%'"
                    + " OR 'egg' <% title",
                String.class));
    assertThat(plan).contains("notes_title_trgm_idx", "notes_body_trgm_idx");
  }

  private List<String> search(String text) {
    return notes
        .findPageByOwner(
            ownerId, LikePatterns.contains(text), LikePatterns.words(text), null, null, 10)
        .stream()
        .map(Note::title)
        .toList();
  }
}
