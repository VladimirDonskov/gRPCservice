box.cfg{
    listen = os.getenv('TARANTOOL_PORT') or 3301,
    log_level = 5,
    memtx_memory = 512 * 1024 * 1024,
    wal_dir = './wal',
    memtx_dir = './data',
}

local user = os.getenv('TARANTOOL_USER') or 'admin'
local password = os.getenv('TARANTOOL_PASSWORD') or 'secret'
if not box.schema.user.exists(user) then
    box.schema.user.create(user, { password = password })
end
box.schema.user.grant(user, 'read,write,execute', 'universe', nil, { if_not_exists = true })
box.schema.space.create('KV', {
    if_not_exists = true,
})

box.space.KV:format({
    { name = 'key', type = 'string'                       },
    { name = 'value', type = 'varbinary', is_nullable = true },
})
box.space.KV:create_index('primary', {
    type = 'TREE',
    unique = true,
    parts = { 'key' },
    if_not_exists = true,
})

function kv_range_page(since, to, limit)
    local result = {}
    local iter = box.space.KV.index.primary:pairs(
        since,
        { iterator = 'GE' }
    )
    local count = 0
    for _, tuple in iter do
        local key = tuple[1]
        if key > to then break end
        table.insert(result, tuple)
        count = count + 1
        if count >= limit then break end
    end
    return result
end
_G.kv_range_page = kv_range_page
print('KV space initialized. Listening on ' .. (os.getenv('TARANTOOL_PORT') or '3301'))