-- liquibase formatted sql
--
-- Brings a database installed with the released 5.0.0 (or upgraded to it) to the schema of 5.1.0.
-- The changes below were added to update_db_newsletter-4.0.4-5.0.0.sql and to the creation scripts after 5.0.0 was released:
-- a database already at 5.0.0 never runs a script whose target is 5.0.0, nor the creation scripts, so it kept the column
-- template_file_key, read by no code anymore, and had none of the columns below.
-- Three kinds of databases reach this script: a 5.0.0 database (it lacks everything), a Lutece 7 database taken over through
-- update_db_newsletter-4.0.4-5.0.0.sql, and a database created from the 5.1.0 creation scripts (they have everything).
-- Every changeset is therefore guarded on the state of the schema, never on the identifier of an older changeset, and is marked
-- as ran when its change is already there. The guards on information_schema come in two changesets with the same body:
-- database() exists on MariaDB and MySQL only, current_schema() on PostgreSQL.
--

--
-- The template of a newsletter is designated by its name (column template_name, formerly template_file_key): the name of a file of the
-- folder WEB-INF/templates/skin/plugins/newsletter/templates, chosen in the feature Newsletter template, which warns when that file is missing.
-- The values are kept as they are: a file name stays valid. A template uploaded from the back office of 5.0.0 holds the numeric key of a
-- core_file row instead, that SQL cannot turn into a file: copy the content of that core_file row into a file of the templates folder,
-- then choose that file in the modification screen of the template (the screen shows the template as missing until then).
--
-- changeset newsletter:update_db_newsletter-5.0.0-5.1.0.sql dbms:mariadb,mysql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = database() AND table_name = 'newsletter_template' AND column_name = 'template_file_key'
ALTER TABLE newsletter_template RENAME COLUMN template_file_key TO template_name;

-- changeset newsletter:update_db_newsletter-5.0.0-5.1.0.sql-postgreSQL dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = 'newsletter_template' AND column_name = 'template_file_key'
ALTER TABLE newsletter_template RENAME COLUMN template_file_key TO template_name;

--
-- At least one template must be available: the default template shipped with the plugin is declared when it is missing
-- (the templates uploaded from the back office of 5.0.0 can no longer be rendered, see above).
--
-- changeset newsletter:update_db_newsletter-5.0.0-5.1.0.sql-rev1.sql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM newsletter_template WHERE topic_type = 'NEWSLETTER_TEMPLATE' AND template_name = 'model_newsletter.html'
INSERT INTO newsletter_template ( id_template, description, template_name, picture_file_key, workgroup_key, topic_type, sections )
SELECT COALESCE( MAX( id_template ), 0 ) + 1, 'newsletter_model', 'model_newsletter.html', 'model-newsletter.svg', 'all', 'NEWSLETTER_TEMPLATE', 2 FROM newsletter_template;

--
-- A subscriber can be suspended: it keeps its subscriptions but receives no newsletter (status 1 active, 0 suspended)
--
-- changeset newsletter:update_db_newsletter-5.0.0-5.1.0.sql-rev2.sql dbms:mariadb,mysql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = database() AND table_name = 'newsletter_subscriber_details' AND column_name = 'status'
ALTER TABLE newsletter_subscriber_details ADD COLUMN status SMALLINT DEFAULT 1 NOT NULL;

-- changeset newsletter:update_db_newsletter-5.0.0-5.1.0.sql-rev2-postgreSQL.sql dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = 'newsletter_subscriber_details' AND column_name = 'status'
ALTER TABLE newsletter_subscriber_details ADD COLUMN status SMALLINT DEFAULT 1 NOT NULL;

-- changeset newsletter:update_db_newsletter-5.0.0-5.1.0.sql-rev3.sql dbms:mariadb,mysql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = database() AND table_name = 'newsletter_subscriber_details' AND column_name = 'date_status_update'
ALTER TABLE newsletter_subscriber_details ADD COLUMN date_status_update TIMESTAMP NULL;

-- changeset newsletter:update_db_newsletter-5.0.0-5.1.0.sql-rev3-postgreSQL.sql dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = 'newsletter_subscriber_details' AND column_name = 'date_status_update'
ALTER TABLE newsletter_subscriber_details ADD COLUMN date_status_update TIMESTAMP NULL;

-- changeset newsletter:update_db_newsletter-5.0.0-5.1.0.sql-rev4.sql dbms:mariadb,mysql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema = database() AND table_name = 'newsletter_subscriber' AND index_name = 'index_newsletter_subscriber_confirmed'
CREATE INDEX index_newsletter_subscriber_confirmed ON newsletter_subscriber (id_newsletter, confirmed);

-- changeset newsletter:update_db_newsletter-5.0.0-5.1.0.sql-rev4-postgreSQL.sql dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM pg_indexes WHERE schemaname = current_schema() AND indexname = 'index_newsletter_subscriber_confirmed'
CREATE INDEX index_newsletter_subscriber_confirmed ON newsletter_subscriber (id_newsletter, confirmed);

--
-- The editor of the composition of the newsletters: grapesjs (the visual email builder shipped with the plugin, by default) or lutece (the rich
-- text editor of the back office, with the profile configured for the newsletter plugin in the Text editor tab of the technical settings)
--
-- changeset newsletter:update_db_newsletter-5.0.0-5.1.0.sql-rev5.sql dbms:mariadb,mysql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = database() AND table_name = 'newsletter_properties' AND column_name = 'editor'
ALTER TABLE newsletter_properties ADD COLUMN editor VARCHAR(50) DEFAULT 'grapesjs' NOT NULL;

-- changeset newsletter:update_db_newsletter-5.0.0-5.1.0.sql-rev5-postgreSQL.sql dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = 'newsletter_properties' AND column_name = 'editor'
ALTER TABLE newsletter_properties ADD COLUMN editor VARCHAR(50) DEFAULT 'grapesjs' NOT NULL;
