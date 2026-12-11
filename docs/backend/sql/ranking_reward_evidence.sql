-- 1. 확인할 내공 원장 식별자 한 개를 첫 번째 바인드 변수에 전달
-- 2. 수련 보상이면 이벤트를 발생 시각과 순번 순으로 조회, 퀘스트 보상이면 수령 근거 조회
SELECT l.id AS ledger_id, l.user_id, l.entry_type, l.amount, l.created_at AS credited_at,
       r.session_id, s.calc_version, r.rule_version, r.calc_input,
       e.seq, e.type, e.source, e.reason, e.occurred_at, e.created_at AS received_at, e.payload,
       q.quest_code, q.claimed_at, q.progress AS quest_progress
FROM inner_power_ledger l
LEFT JOIN session_rewards r ON r.id = l.session_reward_id
LEFT JOIN focus_sessions s ON s.id = r.session_id
LEFT JOIN session_events e ON e.session_id = s.id
LEFT JOIN quest_claims q ON q.id = l.quest_claim_id
WHERE l.id = ?
ORDER BY e.occurred_at, e.seq;
