-- liquibase formatted sql
--
-- Brings the core tables of a database of the released 5.1.0 to 5.1.1: the feature and the dashboard below were added to
-- update_db_core_newsletter-4.0.4-5.0.0.sql and to init_core_newsletter.sql after 5.0.0 was released, so a database that was already at 5.0.0
-- never got them. They were first written in update_db_core_newsletter-5.0.0-5.1.0.sql, after 5.1.0 was built. Each changeset is guarded on
-- the row it inserts (a database that has it marks the changeset as ran), and on the former changeset (a row that an administrator
-- deleted afterwards must not come back).
--
-- No right is granted here: an administrator assigns the feature NEWSLETTER_SUBSCRIBER_MANAGEMENT to the users (core_user_right or a
-- role) and the RBAC permissions of the resource type NEWSLETTER_SUBSCRIBER (Roles management). The per newsletter subscriber management
-- (list, add, import, export, unsubscribe) stays under the feature NEWSLETTER_MANAGEMENT, as in 5.0.0.
--

--
-- Feature of the management of the subscribers of all the newsletters, as declared in newsletter.xml
--
-- changeset newsletter:update_db_core_newsletter-5.1.0-5.1.1.sql
-- preconditions onFail:MARK_RAN onError:HALT
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM core_admin_right WHERE id_right = 'NEWSLETTER_SUBSCRIBER_MANAGEMENT'
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM DATABASECHANGELOG WHERE ID = 'update_db_core_newsletter-5.0.0-5.1.0.sql' AND AUTHOR = 'newsletter'
-- comment formerly update_db_core_newsletter-5.0.0-5.1.0.sql
INSERT INTO core_admin_right (id_right,name,level_right,admin_url,description,is_updatable,plugin_name,id_feature_group,icon_url,documentation_url) VALUES ('NEWSLETTER_SUBSCRIBER_MANAGEMENT','newsletter.adminFeature.newsletter_subscriber_management.name',2,'jsp/admin/plugins/newsletter/ManageSubscribersGlobal.jsp','newsletter.adminFeature.newsletter_subscriber_management.description',0,'newsletter','USERS','ti ti-users', NULL);

--
-- Dashboard of the subscriptions awaiting confirmation, in the zone used by init_core_newsletter.sql. The core shows it only to the
-- administrators holding the feature NEWSLETTER_SUBSCRIBER_MANAGEMENT (dashboard-feature-right of newsletter.xml): nobody sees it until
-- that feature is assigned.
--
-- changeset newsletter:update_db_core_newsletter-5.1.0-5.1.1.sql-rev1.sql
-- preconditions onFail:MARK_RAN onError:HALT
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM core_dashboard WHERE dashboard_name = 'NEWSLETTER_PENDING_SUBSCRIPTIONS'
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM DATABASECHANGELOG WHERE ID = 'update_db_core_newsletter-5.0.0-5.1.0.sql-rev1.sql' AND AUTHOR = 'newsletter'
-- comment formerly update_db_core_newsletter-5.0.0-5.1.0.sql-rev1.sql
INSERT INTO core_dashboard(dashboard_name, dashboard_column, dashboard_order) VALUES('NEWSLETTER_PENDING_SUBSCRIPTIONS', 5, 2);
