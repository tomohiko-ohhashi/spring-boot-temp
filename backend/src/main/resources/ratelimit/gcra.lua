-- One rate limit check, atomic in Valkey/Redis: the generic cell rate algorithm (GCRA).
--
-- The key holds one number, the "theoretical arrival time" (TAT): when the bucket would be empty
-- again if no more calls came. Each allowed call pushes it on by one interval. A call is refused
-- while the TAT is more than a whole period ahead of now. One small key per caller, no counters to
-- reset, and the time comes from the server, so backend instances with different clocks agree.
--
-- KEYS[1]  the caller's key
-- ARGV[1]  interval: period / limit, in microseconds
-- ARGV[2]  period, in microseconds
-- Returns 0 when allowed, or the microseconds until the next call would be allowed.
local interval = tonumber(ARGV[1])
local period = tonumber(ARGV[2])
local time = redis.call('TIME')
local now = tonumber(time[1]) * 1000000 + tonumber(time[2])

local tat = tonumber(redis.call('GET', KEYS[1]) or now)
if tat < now then
  tat = now
end
local next_tat = tat + interval
local allowed_at = next_tat - period
if allowed_at > now then
  return allowed_at - now
end
-- Kept only as long as it matters: once the TAT has passed, the caller starts afresh.
redis.call('SET', KEYS[1], string.format('%.0f', next_tat), 'PX', math.ceil((next_tat - now) / 1000))
return 0
