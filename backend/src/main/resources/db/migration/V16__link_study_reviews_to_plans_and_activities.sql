ALTER TABLE app.study_plan_item ADD COLUMN review_id UUID;
ALTER TABLE app.study_activity ADD COLUMN review_id UUID;

ALTER TABLE app.study_plan_item
  ADD CONSTRAINT fk_study_plan_item_review
  FOREIGN KEY (review_id,owner_id) REFERENCES app.study_review(id,owner_id);
ALTER TABLE app.study_activity
  ADD CONSTRAINT fk_study_activity_review
  FOREIGN KEY (review_id,owner_id) REFERENCES app.study_review(id,owner_id);

CREATE UNIQUE INDEX uq_study_plan_item_review_per_plan
  ON app.study_plan_item(owner_id,plan_id,review_id) WHERE review_id IS NOT NULL;
CREATE UNIQUE INDEX uq_study_activity_review
  ON app.study_activity(owner_id,review_id) WHERE review_id IS NOT NULL;
CREATE INDEX ix_study_plan_item_review
  ON app.study_plan_item(owner_id,review_id) WHERE review_id IS NOT NULL;
