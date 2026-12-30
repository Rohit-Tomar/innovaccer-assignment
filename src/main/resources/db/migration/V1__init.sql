-- tenant_id comes first in every key, so one health plan can never collide with or read another.

CREATE TABLE source_record (
	tenant_id      text        NOT NULL,
	source         text        NOT NULL,
	member_id      text        NOT NULL,
	content_hash   text        NOT NULL,
	raw            json        NOT NULL,
	schema_version text        NOT NULL,
	snapshot_date  date,                    -- null for claims: that feed carries no snapshot date
	received_at    timestamptz NOT NULL DEFAULT now(),
	PRIMARY KEY (tenant_id, source, member_id, content_hash)
);

CREATE TABLE golden_record (
	tenant_id              text        NOT NULL,
	primary_member_id      text        NOT NULL,
	member_ids             text[]      NOT NULL,
	first_name             text,
	last_name              text,
	sex                    text,
	birth_year             integer,
	preferred_language     text,
	phone                  text,
	care_manager           text,
	risk_score             numeric,
	open_gaps              text[]      NOT NULL,
	closed_gaps            text[]      NOT NULL,
	unknown_gaps           text[]      NOT NULL,
	last_contact_at        timestamptz,
	last_contact_outcome   text,
	opted_out              boolean     NOT NULL,
	deceased               boolean     NOT NULL,
	deceased_date          date,
	do_not_contact         boolean     NOT NULL,
	do_not_contact_reasons text[]      NOT NULL,
	data_flags             text[]      NOT NULL,
	snapshot_date          date        NOT NULL,
	updated_at             timestamptz NOT NULL DEFAULT now(),
	PRIMARY KEY (tenant_id, primary_member_id)
);

CREATE INDEX golden_record_worklist ON golden_record (tenant_id, care_manager)
	WHERE NOT do_not_contact AND cardinality(open_gaps) > 0;

CREATE TABLE member_identity (
	tenant_id         text NOT NULL,
	member_id         text NOT NULL,
	primary_member_id text NOT NULL,
	person_key        text,                 -- SHA-256, never the plain name or phone
	PRIMARY KEY (tenant_id, member_id),
	FOREIGN KEY (tenant_id, primary_member_id) REFERENCES golden_record (tenant_id, primary_member_id)
);

CREATE INDEX member_identity_person ON member_identity (tenant_id, person_key);
CREATE INDEX member_identity_primary ON member_identity (tenant_id, primary_member_id);

CREATE TABLE merge_audit (
	id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
	tenant_id  text        NOT NULL,
	run_id     uuid,
	member_ids text[]      NOT NULL,
	decision   text        NOT NULL,
	rule       text        NOT NULL,
	created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX merge_audit_members ON merge_audit (tenant_id, member_ids, id);

CREATE TABLE dead_letter (
	tenant_id    text        NOT NULL,
	source       text        NOT NULL,
	content_hash text        NOT NULL,
	raw          json        NOT NULL,
	reason       text        NOT NULL,
	field        text,
	run_id       uuid        NOT NULL,
	created_at   timestamptz NOT NULL DEFAULT now(),
	PRIMARY KEY (tenant_id, source, content_hash)
);

CREATE TABLE ingest_run (
	tenant_id   text        NOT NULL,
	run_id      uuid        NOT NULL,
	source      text        NOT NULL,
	status      text        NOT NULL,
	received    integer     NOT NULL,
	inserted    integer     NOT NULL,
	refreshed   integer     NOT NULL,
	unchanged   integer     NOT NULL,
	rejected    integer     NOT NULL,
	error_type  text,
	finished_at timestamptz NOT NULL,
	PRIMARY KEY (tenant_id, run_id)
);

CREATE INDEX ingest_run_latest ON ingest_run (tenant_id, finished_at DESC);
