-- Token Bucket Algorithm
-- KEYS[1]: rate limit key
-- ARGV[1]: bucket capacity
-- ARGV[2]: refill rate (tokens per millisecond)
-- ARGV[3]: current timestamp (milliseconds)
-- ARGV[4]: requested tokens
-- Returns: {allowed (1/0), remaining tokens}

local key = KEYS[1]
local capacity = tonumber(ARGV[1])
local refill_rate = tonumber(ARGV[2])
local now = tonumber(ARGV[3])
local requested = tonumber(ARGV[4])

-- Get current bucket state
local last_refill = redis.call('HGET', key, 'last_refill')
local tokens = redis.call('HGET', key, 'tokens')

-- Initialize bucket if it doesn't exist
if last_refill == false then
    last_refill = now
    tokens = capacity
else
    last_refill = tonumber(last_refill)
    tokens = tonumber(tokens)
end

-- Calculate elapsed time and refill tokens
local elapsed = now - last_refill
if elapsed > 0 then
    local refill_tokens = elapsed * refill_rate
    tokens = math.min(capacity, tokens + refill_tokens)
end

local allowed = 0
local remaining = tokens

-- Check if we have enough tokens
if tokens >= requested then
    tokens = tokens - requested
    allowed = 1
    remaining = tokens

    -- Update bucket state
    redis.call('HSET', key, 'last_refill', now)
    redis.call('HSET', key, 'tokens', tokens)
end

return {allowed, remaining}
