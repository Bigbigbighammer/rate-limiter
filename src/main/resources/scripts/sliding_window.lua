-- Sliding Window Algorithm
-- KEYS[1]: current window key
-- KEYS[2]: previous window key
-- ARGV[1]: window size (milliseconds)
-- ARGV[2]: current timestamp
-- ARGV[3]: limit
-- Returns: {allowed (1/0), remaining}

local current_key = KEYS[1]
local previous_key = KEYS[2]
local window_size = tonumber(ARGV[1])
local now = tonumber(ARGV[2])
local limit = tonumber(ARGV[3])

-- Get counts from current and previous windows
local current_count = redis.call('GET', current_key)
if current_count == false then
    current_count = 0
else
    current_count = tonumber(current_count)
end

local previous_count = redis.call('GET', previous_key)
if previous_count == false then
    previous_count = 0
else
    previous_count = tonumber(previous_count)
end

-- Calculate weight based on position in current window
local window_start = math.floor(now / window_size) * window_size
local elapsed = now - window_start
local weight = 1 - (elapsed / window_size)

-- Estimate count using weighted previous window
local estimated_count = current_count + (previous_count * weight)

local allowed = 0
local remaining = 0

-- Check if under limit
if estimated_count < limit then
    -- Increment current window
    local new_count = redis.call('INCR', current_key)

    -- Set expiry if this is a new window (TTL = 2 window sizes to keep previous window available)
    if new_count == 1 then
        redis.call('PEXPIRE', current_key, window_size * 2)
    end

    allowed = 1
    remaining = limit - new_count
end

return {allowed, remaining}
