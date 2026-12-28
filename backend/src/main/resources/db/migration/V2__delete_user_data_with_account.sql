-- Deleting a user now also deletes everything that belongs to that user, in the same step.
-- Problems and hints stay: they are shared by all users and hold no personal data.

ALTER TABLE user_problem_progress
  DROP CONSTRAINT user_problem_progress_user_id_fkey,
  ADD CONSTRAINT user_problem_progress_user_id_fkey
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE;

ALTER TABLE usage_tracking
  DROP CONSTRAINT usage_tracking_user_id_fkey,
  ADD CONSTRAINT usage_tracking_user_id_fkey
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE;

ALTER TABLE code_check_history
  DROP CONSTRAINT code_check_history_user_id_fkey,
  ADD CONSTRAINT code_check_history_user_id_fkey
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE;
