package com.example.app.note;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.app.TestcontainersConfiguration;
import com.example.app.user.Role;
import com.example.app.user.UserMapper;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;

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
    assertThat(notes.findPageByOwner(stranger, null, null, 10)).isEmpty();
  }

  @Test
  void pagesAreNewestFirst() {
    notes.insert(ownerId, "first", "");
    Note second = notes.insert(ownerId, "second", "");
    notes.update(second.id(), ownerId, "second (edited)", "", 0);

    List<Note> firstPage = notes.findPageByOwner(ownerId, null, null, 1);
    assertThat(firstPage).extracting(Note::title).containsExactly("second (edited)");

    Note last = firstPage.getLast();
    assertThat(notes.findPageByOwner(ownerId, last.updatedAt(), last.id(), 10))
        .extracting(Note::title)
        .containsExactly("first");
  }
}
