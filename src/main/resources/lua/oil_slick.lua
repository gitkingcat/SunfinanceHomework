-- KEYS: [meta, leaderboard, freeze:op1, freeze:op2, ...]
-- ARGV: [initiatorId, cost(10), ttlSeconds]
-- Returns: -2 (Redis miss), -1 (not ACTIVE), -3 (insufficient points), -4 (not in leaderboard), >=0 (new initiator score)

local meta = redis.call('HGETALL', KEYS[1])
if #meta == 0 then
    return -2
end

local status = nil
for i = 1, #meta, 2 do
    if meta[i] == 'status' then
        status = meta[i + 1]
    end
end

if status ~= 'ACTIVE' then
    return -1
end

local initiatorId = ARGV[1]
local cost = tonumber(ARGV[2])
local ttlSeconds = tonumber(ARGV[3])

local initiatorScore = redis.call('ZSCORE', KEYS[2], initiatorId)
if not initiatorScore then
    return -4
end

if tonumber(initiatorScore) < cost then
    return -3
end

local newScore = redis.call('ZINCRBY', KEYS[2], -cost, initiatorId)

-- Freeze all opponents with TTL stacking
for i = 3, #KEYS do
    local remaining = redis.call('TTL', KEYS[i])
    local newTtl
    if remaining <= 0 then
        newTtl = ttlSeconds
    else
        newTtl = remaining + ttlSeconds
    end
    redis.call('SET', KEYS[i], '1', 'EX', newTtl)
end

return math.floor(tonumber(newScore))
