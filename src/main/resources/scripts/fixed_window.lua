-- Fixed Window Algorithm
-- KEYS[1]: rate limit key
-- ARGV[1]: window size (milliseconds)
-- ARGV[2]: current timestamp
-- ARGV[3]: limit
-- Returns: {allowed (1/0), remaining}

local key = KEYS[1]
local window_size = tonumber(ARGV[1])
local now = tonumber(ARGV[2])
local limit = tonumber(ARGV[3])

-- Calculate window start time
local window_start = math.floor(now / window_size) * window_size

-- Create window-specific key
local window_key = key .. ':' .. window_start

-- Get current count from window
local count = redis.call('GET', window_key)
if count == false then
    count = 0
else
    count = tonumber(count)
end

local allowed = 0
local remaining = 0

-- Check if under limit
if count < limit then
    -- Increment count
    local new_count = redis.call('INCR', window_key)

    -- Set expiry if this is a new window
    if new_count == 1 then
        redis.call('PEXPIRE', window_key, window_size)
    end

    allowed = 1
    remaining = limit - new_count
end

return {allowed, remaining}
