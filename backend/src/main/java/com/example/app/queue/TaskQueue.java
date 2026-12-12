package com.example.app.queue;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** Adds tasks for {@link TaskHandler}s to run in the background. */
@Service
public class TaskQueue {

  private final TaskQueueMapper tasks;
  private final JsonMapper json;

  TaskQueue(TaskQueueMapper tasks, JsonMapper json) {
    this.tasks = tasks;
    this.json = json;
  }

  /**
   * Adds a task. Call it inside the transaction of the change that needs it: the task is saved only
   * if that change is, and a worker can see it only after the commit.
   *
   * @param type the handler's {@link TaskHandler#type()}
   * @param payload the handler's input, saved as JSON
   * @return the task's id (its row in {@code task_queue})
   */
  @Transactional
  public UUID add(String type, Object payload) {
    return tasks.insert(type, json.writeValueAsString(payload));
  }
}
