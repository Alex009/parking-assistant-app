-- BigQuery Standard SQL. Replace YOUR_PROJECT.analytics_PROPERTY_ID with the
-- Analytics export dataset shown in Firebase → Integrations → BigQuery.
-- Queries scan the last 28 daily partitions; intraday tables are excluded.
CREATE TEMP FUNCTION txt(p ANY TYPE, k STRING) AS (
  (SELECT value.string_value FROM UNNEST(p) WHERE key = k LIMIT 1)
);
CREATE TEMP FUNCTION num(p ANY TYPE, k STRING) AS (
  (SELECT value.int_value FROM UNNEST(p) WHERE key = k LIMIT 1)
);

-- 1. Level difficulty. COUNT DISTINCT attempt_id avoids treating repeated
-- starts/retries as unique people. Interrupted attempts are not proven failures.
WITH e AS (
  SELECT event_name, txt(event_params, 'attempt_id') attempt_id,
    txt(event_params, 'level_type') level_type,
    num(event_params, 'level_number') level_number,
    txt(event_params, 'outcome') outcome,
    num(event_params, 'elapsed_ms') elapsed_ms,
    num(event_params, 'contacts') contacts,
    num(event_params, 'rewinds') rewinds,
    num(event_params, 'stars') stars
  FROM `YOUR_PROJECT.analytics_PROPERTY_ID.events_*`
  WHERE _TABLE_SUFFIX BETWEEN FORMAT_DATE('%Y%m%d', DATE_SUB(CURRENT_DATE(), INTERVAL 28 DAY))
    AND FORMAT_DATE('%Y%m%d', CURRENT_DATE())
    AND event_name IN ('level_start', 'level_end', 'level_interrupted')
)
SELECT level_type, level_number,
  COUNT(DISTINCT IF(event_name = 'level_start', attempt_id, NULL)) starts,
  COUNT(DISTINCT IF(outcome = 'completed', attempt_id, NULL)) completed,
  COUNT(DISTINCT IF(outcome = 'restart', attempt_id, NULL)) restarted,
  COUNT(DISTINCT IF(outcome = 'exit', attempt_id, NULL)) exited,
  COUNT(DISTINCT IF(outcome = 'demonstration', attempt_id, NULL)) switched_to_demo,
  COUNT(DISTINCT IF(event_name = 'level_interrupted', attempt_id, NULL)) interrupted,
  SAFE_DIVIDE(COUNT(DISTINCT IF(outcome = 'completed', attempt_id, NULL)),
    COUNT(DISTINCT IF(event_name = 'level_start', attempt_id, NULL))) completion_rate,
  AVG(IF(outcome = 'completed', elapsed_ms / 1000.0, NULL)) completed_seconds,
  AVG(IF(outcome = 'completed', stars, NULL)) completed_stars,
  AVG(IF(event_name = 'level_end', contacts, NULL)) contacts_per_closed_attempt,
  AVG(IF(event_name = 'level_end', rewinds, NULL)) rewinds_per_closed_attempt
FROM e WHERE attempt_id IN (SELECT attempt_id FROM e WHERE event_name = 'level_start')
GROUP BY level_type, level_number ORDER BY level_type, level_number;
-- Only attempts with a start in this window enter the rate. Recent open attempts
-- are still incomplete; compare cohorts with the same observation period.

-- 2. D1 / D7 retention of genuinely new local installs, separating existing players
-- who first received Analytics in an update. Immature cohort rates are NULL.
WITH e AS (
  SELECT user_pseudo_id, PARSE_DATE('%Y%m%d', event_date) d, event_name,
    txt(event_params, 'player_cohort') cohort
  FROM `YOUR_PROJECT.analytics_PROPERTY_ID.events_*`
  WHERE _TABLE_SUFFIX BETWEEN FORMAT_DATE('%Y%m%d', DATE_SUB(CURRENT_DATE(), INTERVAL 28 DAY))
    AND FORMAT_DATE('%Y%m%d', CURRENT_DATE()) AND user_pseudo_id IS NOT NULL
), new_users AS (
  SELECT DISTINCT user_pseudo_id FROM e WHERE event_name = 'analytics_ready' AND cohort = 'new'
), first_seen AS (
  SELECT user_pseudo_id, MIN(d) first_day FROM e
  WHERE event_name = 'first_open' AND user_pseudo_id IN (SELECT user_pseudo_id FROM new_users)
  GROUP BY user_pseudo_id
), flags AS (
  SELECT f.user_pseudo_id, f.first_day,
    COUNTIF(DATE_DIFF(e.d, f.first_day, DAY) = 1) > 0 d1,
    COUNTIF(DATE_DIFF(e.d, f.first_day, DAY) = 7) > 0 d7
  FROM first_seen f LEFT JOIN e ON f.user_pseudo_id = e.user_pseudo_id
    -- Keep first-open users who never reached a screen in the denominator.
    AND e.event_name IN ('session_start', 'screen_view', 'user_engagement')
  GROUP BY f.user_pseudo_id, f.first_day
)
SELECT first_day, COUNT(*) users,
  IF(first_day < CURRENT_DATE(), COUNTIF(d1) / COUNT(*), NULL) d1_retention,
  IF(first_day <= DATE_SUB(CURRENT_DATE(), INTERVAL 7 DAY), COUNTIF(d7) / COUNT(*), NULL) d7_retention
FROM flags GROUP BY first_day ORDER BY first_day;

-- 3. Feature adoption. Compare user counts, not raw action counts alone.
SELECT event_name, txt(event_params, 'feature') feature,
  txt(event_params, 'action') action, txt(event_params, 'content_type') content_type,
  COUNT(DISTINCT user_pseudo_id) users, COUNT(*) events
FROM `YOUR_PROJECT.analytics_PROPERTY_ID.events_*`
WHERE _TABLE_SUFFIX BETWEEN FORMAT_DATE('%Y%m%d', DATE_SUB(CURRENT_DATE(), INTERVAL 28 DAY))
  AND FORMAT_DATE('%Y%m%d', CURRENT_DATE())
  AND event_name IN ('feature_use', 'saved_parking', 'editor_action', 'driving_action', 'share', 'parking_import')
GROUP BY event_name, feature, action, content_type ORDER BY users DESC;
