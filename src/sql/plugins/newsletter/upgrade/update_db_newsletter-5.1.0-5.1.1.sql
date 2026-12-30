-- liquibase formatted sql
--
-- Brings a database of the released 5.1.0 to 5.1.1. These changes were first written in update_db_newsletter-5.0.0-5.1.0.sql, after 5.1.0
-- was built: the released 5.1.0 has no upgrade script, a database that went from 5.0.0 to 5.1.0 kept the column template_file_key, that the
-- code of 5.1.0 does not read anymore, and had none of the columns below.
-- Several kinds of databases reach this script: a 5.0.0 database, upgraded to 5.1.0 or not (it lacks everything), a database created by the
-- released 5.1.0 (it lacks the generated identifiers), a Lutece 7 database taken over through update_db_newsletter-4.0.4-5.0.0.sql, and a
-- database of a former 5.1.0-SNAPSHOT (it has everything). Every changeset is therefore guarded on the state of the schema and is marked as
-- ran when its change is already there. The default template is guarded on the former changeset too: a template that an administrator deleted
-- must not come back. The guards on information_schema come in two changesets with the same body: database() exists on MariaDB and MySQL
-- only, current_schema() on PostgreSQL.
--

--
-- The template of a newsletter is designated by its name (column template_name, formerly template_file_key): the name of a file of the
-- folder WEB-INF/templates/skin/plugins/newsletter/templates, chosen in the feature Newsletter template, which warns when that file is missing.
-- The values are kept as they are: a file name stays valid. A template uploaded from the back office of 5.0.0 holds the numeric key of a
-- core_file row instead, that SQL cannot turn into a file: copy the content of that core_file row into a file of the templates folder,
-- then choose that file in the modification screen of the template (the screen shows the template as missing until then).
--
-- changeset newsletter:update_db_newsletter-5.1.0-5.1.1.sql dbms:mariadb,mysql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = database() AND table_name = 'newsletter_template' AND column_name = 'template_file_key'
-- comment formerly update_db_newsletter-5.0.0-5.1.0.sql
ALTER TABLE newsletter_template RENAME COLUMN template_file_key TO template_name;

-- changeset newsletter:update_db_newsletter-5.1.0-5.1.1.sql-postgreSQL dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = 'newsletter_template' AND column_name = 'template_file_key'
-- comment formerly update_db_newsletter-5.0.0-5.1.0.sql-postgreSQL
ALTER TABLE newsletter_template RENAME COLUMN template_file_key TO template_name;

--
-- At least one template must be available: the default template shipped with the plugin is declared when it is missing
-- (the templates uploaded from the back office of 5.0.0 can no longer be rendered, see above).
--
-- changeset newsletter:update_db_newsletter-5.1.0-5.1.1.sql-rev1.sql
-- preconditions onFail:MARK_RAN onError:HALT
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM newsletter_template WHERE topic_type = 'NEWSLETTER_TEMPLATE' AND template_name = 'model_newsletter.html'
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM DATABASECHANGELOG WHERE ID = 'update_db_newsletter-5.0.0-5.1.0.sql-rev1.sql' AND AUTHOR = 'newsletter'
-- comment formerly update_db_newsletter-5.0.0-5.1.0.sql-rev1.sql
INSERT INTO newsletter_template ( id_template, description, template_name, picture_file_key, workgroup_key, topic_type, sections )
SELECT COALESCE( MAX( id_template ), 0 ) + 1, 'newsletter_model', 'model_newsletter.html', 'model-newsletter.svg', 'all', 'NEWSLETTER_TEMPLATE', 2 FROM newsletter_template;

--
-- A subscriber can be suspended: it keeps its subscriptions but receives no newsletter (status 1 active, 0 suspended)
--
-- changeset newsletter:update_db_newsletter-5.1.0-5.1.1.sql-rev2.sql dbms:mariadb,mysql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = database() AND table_name = 'newsletter_subscriber_details' AND column_name = 'status'
-- comment formerly update_db_newsletter-5.0.0-5.1.0.sql-rev2.sql
ALTER TABLE newsletter_subscriber_details ADD COLUMN status SMALLINT DEFAULT 1 NOT NULL;

-- changeset newsletter:update_db_newsletter-5.1.0-5.1.1.sql-rev2-postgreSQL.sql dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = 'newsletter_subscriber_details' AND column_name = 'status'
-- comment formerly update_db_newsletter-5.0.0-5.1.0.sql-rev2-postgreSQL.sql
ALTER TABLE newsletter_subscriber_details ADD COLUMN status SMALLINT DEFAULT 1 NOT NULL;

-- changeset newsletter:update_db_newsletter-5.1.0-5.1.1.sql-rev3.sql dbms:mariadb,mysql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = database() AND table_name = 'newsletter_subscriber_details' AND column_name = 'date_status_update'
-- comment formerly update_db_newsletter-5.0.0-5.1.0.sql-rev3.sql
ALTER TABLE newsletter_subscriber_details ADD COLUMN date_status_update TIMESTAMP NULL;

-- changeset newsletter:update_db_newsletter-5.1.0-5.1.1.sql-rev3-postgreSQL.sql dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = 'newsletter_subscriber_details' AND column_name = 'date_status_update'
-- comment formerly update_db_newsletter-5.0.0-5.1.0.sql-rev3-postgreSQL.sql
ALTER TABLE newsletter_subscriber_details ADD COLUMN date_status_update TIMESTAMP NULL;

-- changeset newsletter:update_db_newsletter-5.1.0-5.1.1.sql-rev4.sql dbms:mariadb,mysql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema = database() AND table_name = 'newsletter_subscriber' AND index_name = 'index_newsletter_subscriber_confirmed'
-- comment formerly update_db_newsletter-5.0.0-5.1.0.sql-rev4.sql
CREATE INDEX index_newsletter_subscriber_confirmed ON newsletter_subscriber (id_newsletter, confirmed);

-- changeset newsletter:update_db_newsletter-5.1.0-5.1.1.sql-rev4-postgreSQL.sql dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM pg_indexes WHERE schemaname = current_schema() AND indexname = 'index_newsletter_subscriber_confirmed'
-- comment formerly update_db_newsletter-5.0.0-5.1.0.sql-rev4-postgreSQL.sql
CREATE INDEX index_newsletter_subscriber_confirmed ON newsletter_subscriber (id_newsletter, confirmed);

--
-- The editor of the composition of the newsletters: grapesjs (the visual email builder shipped with the plugin, by default) or lutece (the rich
-- text editor of the back office, with the profile configured for the newsletter plugin in the Text editor tab of the technical settings)
--
-- changeset newsletter:update_db_newsletter-5.1.0-5.1.1.sql-rev5.sql dbms:mariadb,mysql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = database() AND table_name = 'newsletter_properties' AND column_name = 'editor'
-- comment formerly update_db_newsletter-5.0.0-5.1.0.sql-rev5.sql
ALTER TABLE newsletter_properties ADD COLUMN editor VARCHAR(50) DEFAULT 'grapesjs' NOT NULL;

-- changeset newsletter:update_db_newsletter-5.1.0-5.1.1.sql-rev5-postgreSQL.sql dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = 'newsletter_properties' AND column_name = 'editor'
-- comment formerly update_db_newsletter-5.0.0-5.1.0.sql-rev5-postgreSQL.sql
ALTER TABLE newsletter_properties ADD COLUMN editor VARCHAR(50) DEFAULT 'grapesjs' NOT NULL;

-- changeset newsletter:update_db_newsletter-5.1.0-5.1.1.sql-newsletter_description-autoincrement dbms:mariadb,mysql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = database() AND table_name = 'newsletter_description' AND column_name = 'id_newsletter' AND extra LIKE '%auto_increment%'
-- comment formerly update_db_newsletter-5.0.0-5.1.0.sql-newsletter_description-autoincrement
-- The identifiers of the newsletters, templates, sendings, subscribers and topics are generated by the database (LUT-36371): they were computed
-- as MAX(id)+1 by the application, so two creations at the same time (two subscriptions from the front office, two instances of a cluster)
-- got the same identifier and one of them failed on the primary key.
-- MariaDB / MySQL: the column becomes AUTO_INCREMENT, whose counter starts after the greatest identifier. The ALTER rebuilds the table, which is
-- locked while it is copied. NO_AUTO_VALUE_ON_ZERO keeps a row of identifier 0 as it is (a Blogs template inserted without identifier by an older
-- module-newsletter-blog) instead of renumbering it.
-- PostgreSQL: the column gets the sequence a serial column has (<table>_<column>_seq, owned by the column), set after the greatest identifier.
-- The default template above is inserted before these changesets with an explicit identifier (MAX+1) on a database that has no generated
-- identifier yet. On a database that already has them, PostgreSQL does not move the sequence on an explicit identifier: plugin-liquibase moves
-- every owned sequence after the greatest identifier at the end of a start that executed changesets (LUT-36235).
SET @lutece_sql_mode = @@SESSION.sql_mode;
SET SESSION sql_mode = CONCAT_WS( ',', NULLIF( @@SESSION.sql_mode, '' ), 'NO_AUTO_VALUE_ON_ZERO' );
ALTER TABLE newsletter_description MODIFY id_newsletter INT NOT NULL AUTO_INCREMENT;
SET SESSION sql_mode = @lutece_sql_mode;

-- changeset newsletter:update_db_newsletter-5.1.0-5.1.1.sql-newsletter_description-autoincrement-postgreSQL dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = 'newsletter_description' AND column_name = 'id_newsletter' AND ( column_default LIKE 'nextval%' OR is_identity = 'YES' )
-- comment formerly update_db_newsletter-5.0.0-5.1.0.sql-newsletter_description-autoincrement-postgreSQL
CREATE SEQUENCE IF NOT EXISTS newsletter_description_id_newsletter_seq;
ALTER SEQUENCE newsletter_description_id_newsletter_seq OWNED BY newsletter_description.id_newsletter;
ALTER TABLE newsletter_description ALTER COLUMN id_newsletter SET DEFAULT nextval( 'newsletter_description_id_newsletter_seq' );
SELECT setval( pg_get_serial_sequence( 'newsletter_description', 'id_newsletter' ), COALESCE( ( SELECT MAX( id_newsletter ) FROM newsletter_description ), 0 ) + 1, false );

-- changeset newsletter:update_db_newsletter-5.1.0-5.1.1.sql-newsletter_template-autoincrement dbms:mariadb,mysql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = database() AND table_name = 'newsletter_template' AND column_name = 'id_template' AND extra LIKE '%auto_increment%'
-- comment formerly update_db_newsletter-5.0.0-5.1.0.sql-newsletter_template-autoincrement
SET @lutece_sql_mode = @@SESSION.sql_mode;
SET SESSION sql_mode = CONCAT_WS( ',', NULLIF( @@SESSION.sql_mode, '' ), 'NO_AUTO_VALUE_ON_ZERO' );
ALTER TABLE newsletter_template MODIFY id_template INT NOT NULL AUTO_INCREMENT;
SET SESSION sql_mode = @lutece_sql_mode;

-- changeset newsletter:update_db_newsletter-5.1.0-5.1.1.sql-newsletter_template-autoincrement-postgreSQL dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = 'newsletter_template' AND column_name = 'id_template' AND ( column_default LIKE 'nextval%' OR is_identity = 'YES' )
-- comment formerly update_db_newsletter-5.0.0-5.1.0.sql-newsletter_template-autoincrement-postgreSQL
CREATE SEQUENCE IF NOT EXISTS newsletter_template_id_template_seq;
ALTER SEQUENCE newsletter_template_id_template_seq OWNED BY newsletter_template.id_template;
ALTER TABLE newsletter_template ALTER COLUMN id_template SET DEFAULT nextval( 'newsletter_template_id_template_seq' );
SELECT setval( pg_get_serial_sequence( 'newsletter_template', 'id_template' ), COALESCE( ( SELECT MAX( id_template ) FROM newsletter_template ), 0 ) + 1, false );

-- changeset newsletter:update_db_newsletter-5.1.0-5.1.1.sql-newsletter_sending-autoincrement dbms:mariadb,mysql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = database() AND table_name = 'newsletter_sending' AND column_name = 'id_sending' AND extra LIKE '%auto_increment%'
-- comment formerly update_db_newsletter-5.0.0-5.1.0.sql-newsletter_sending-autoincrement
SET @lutece_sql_mode = @@SESSION.sql_mode;
SET SESSION sql_mode = CONCAT_WS( ',', NULLIF( @@SESSION.sql_mode, '' ), 'NO_AUTO_VALUE_ON_ZERO' );
ALTER TABLE newsletter_sending MODIFY id_sending INT NOT NULL AUTO_INCREMENT;
SET SESSION sql_mode = @lutece_sql_mode;

-- changeset newsletter:update_db_newsletter-5.1.0-5.1.1.sql-newsletter_sending-autoincrement-postgreSQL dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = 'newsletter_sending' AND column_name = 'id_sending' AND ( column_default LIKE 'nextval%' OR is_identity = 'YES' )
-- comment formerly update_db_newsletter-5.0.0-5.1.0.sql-newsletter_sending-autoincrement-postgreSQL
CREATE SEQUENCE IF NOT EXISTS newsletter_sending_id_sending_seq;
ALTER SEQUENCE newsletter_sending_id_sending_seq OWNED BY newsletter_sending.id_sending;
ALTER TABLE newsletter_sending ALTER COLUMN id_sending SET DEFAULT nextval( 'newsletter_sending_id_sending_seq' );
SELECT setval( pg_get_serial_sequence( 'newsletter_sending', 'id_sending' ), COALESCE( ( SELECT MAX( id_sending ) FROM newsletter_sending ), 0 ) + 1, false );

-- changeset newsletter:update_db_newsletter-5.1.0-5.1.1.sql-newsletter_subscriber_details-autoincrement dbms:mariadb,mysql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = database() AND table_name = 'newsletter_subscriber_details' AND column_name = 'id_subscriber' AND extra LIKE '%auto_increment%'
-- comment formerly update_db_newsletter-5.0.0-5.1.0.sql-newsletter_subscriber_details-autoincrement
SET @lutece_sql_mode = @@SESSION.sql_mode;
SET SESSION sql_mode = CONCAT_WS( ',', NULLIF( @@SESSION.sql_mode, '' ), 'NO_AUTO_VALUE_ON_ZERO' );
ALTER TABLE newsletter_subscriber_details MODIFY id_subscriber INT NOT NULL AUTO_INCREMENT;
SET SESSION sql_mode = @lutece_sql_mode;

-- changeset newsletter:update_db_newsletter-5.1.0-5.1.1.sql-newsletter_subscriber_details-autoincrement-postgreSQL dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = 'newsletter_subscriber_details' AND column_name = 'id_subscriber' AND ( column_default LIKE 'nextval%' OR is_identity = 'YES' )
-- comment formerly update_db_newsletter-5.0.0-5.1.0.sql-newsletter_subscriber_details-autoincrement-postgreSQL
CREATE SEQUENCE IF NOT EXISTS newsletter_subscriber_details_id_subscriber_seq;
ALTER SEQUENCE newsletter_subscriber_details_id_subscriber_seq OWNED BY newsletter_subscriber_details.id_subscriber;
ALTER TABLE newsletter_subscriber_details ALTER COLUMN id_subscriber SET DEFAULT nextval( 'newsletter_subscriber_details_id_subscriber_seq' );
SELECT setval( pg_get_serial_sequence( 'newsletter_subscriber_details', 'id_subscriber' ), COALESCE( ( SELECT MAX( id_subscriber ) FROM newsletter_subscriber_details ), 0 ) + 1, false );

-- changeset newsletter:update_db_newsletter-5.1.0-5.1.1.sql-newsletter_topic-autoincrement dbms:mariadb,mysql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = database() AND table_name = 'newsletter_topic' AND column_name = 'id_topic' AND extra LIKE '%auto_increment%'
-- comment formerly update_db_newsletter-5.0.0-5.1.0.sql-newsletter_topic-autoincrement
SET @lutece_sql_mode = @@SESSION.sql_mode;
SET SESSION sql_mode = CONCAT_WS( ',', NULLIF( @@SESSION.sql_mode, '' ), 'NO_AUTO_VALUE_ON_ZERO' );
ALTER TABLE newsletter_topic MODIFY id_topic INT NOT NULL AUTO_INCREMENT;
SET SESSION sql_mode = @lutece_sql_mode;

-- changeset newsletter:update_db_newsletter-5.1.0-5.1.1.sql-newsletter_topic-autoincrement-postgreSQL dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = 'newsletter_topic' AND column_name = 'id_topic' AND ( column_default LIKE 'nextval%' OR is_identity = 'YES' )
-- comment formerly update_db_newsletter-5.0.0-5.1.0.sql-newsletter_topic-autoincrement-postgreSQL
CREATE SEQUENCE IF NOT EXISTS newsletter_topic_id_topic_seq;
ALTER SEQUENCE newsletter_topic_id_topic_seq OWNED BY newsletter_topic.id_topic;
ALTER TABLE newsletter_topic ALTER COLUMN id_topic SET DEFAULT nextval( 'newsletter_topic_id_topic_seq' );
SELECT setval( pg_get_serial_sequence( 'newsletter_topic', 'id_topic' ), COALESCE( ( SELECT MAX( id_topic ) FROM newsletter_topic ), 0 ) + 1, false );
