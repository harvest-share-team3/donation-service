ALTER TABLE offer ADD COLUMN donor_id VARCHAR(255);
ALTER TABLE offer ADD COLUMN accepted_by VARCHAR(255);
ALTER TABLE offer ADD COLUMN accepted_by_id VARCHAR(255);

ALTER TABLE offer DROP CONSTRAINT offer_status_check;
ALTER TABLE offer ADD CONSTRAINT offer_status_check
    CHECK (status IN ('OPEN', 'ACCEPTED', 'CLAIMED', 'EXPIRED'));

CREATE INDEX offer_status_good_until_idx ON offer (status, good_until);
CREATE INDEX offer_donor_idx ON offer (donor);
