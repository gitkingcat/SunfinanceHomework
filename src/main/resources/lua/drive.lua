-- KEYS: [meta, leaderboard, freeze:{userId}]
-- ARGV: [userId, points]
-- Returns: -2 (Redis miss), -1 (not ACTIVE), -3 (not participant), -4 (frozen), >=0 (new score)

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

local score = redis.call('ZSCORE', KEYS[2], ARGV[1])
if not score then
    return -3
end

local frozen = redis.call('EXISTS', KEYS[3])
if frozen == 1 then
    return -4
end

local newScore = redis.call('ZINCRBY', KEYS[2], tonumber(ARGV[2]), ARGV[1])
return math.floor(tonumber(newScore))
