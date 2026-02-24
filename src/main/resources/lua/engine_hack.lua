-- KEYS: [meta, leaderboard]
-- ARGV: [initiatorId, cost(20), opId1, drain1, opId2, drain2, ...]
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

local initiatorScore = redis.call('ZSCORE', KEYS[2], initiatorId)
if not initiatorScore then
    return -4
end

if tonumber(initiatorScore) < cost then
    return -3
end

local newScore = redis.call('ZINCRBY', KEYS[2], -cost, initiatorId)

-- Drain each opponent by their individual random amount
for i = 3, #ARGV, 2 do
    local opId = ARGV[i]
    local opDrain = tonumber(ARGV[i + 1])
    local opScore = redis.call('ZSCORE', KEYS[2], opId)
    if opScore then
        local newOpScore = math.max(0, math.floor(tonumber(opScore)) - opDrain)
        redis.call('ZADD', KEYS[2], newOpScore, opId)
    end
end

return math.floor(tonumber(newScore))
