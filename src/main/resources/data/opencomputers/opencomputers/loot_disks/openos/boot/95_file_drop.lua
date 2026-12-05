local event = require("event")
local fs = require("filesystem")
local shell = require("shell")
local tty = require("tty")

local function notify(message, failed)
  local cursor = tty.window.cursor
  if cursor and cursor.fileDropNotice then
    cursor:fileDropNotice(message, failed)
  else
    local output = failed and io.stderr or io.stdout
    output:write("\n", message, "\n")
  end
end

-- file_drop(screenAddress, name, bytes) is also available to other operating systems.
event.listen("file_drop", function(_, _, name, data)
  if type(name) ~= "string" or name == "" or name == "." or name == ".." or
     name:find("[/\\:%c]") or type(data) ~= "string" then
    return
  end

  local path = fs.concat(shell.getWorkingDirectory(), name)
  if fs.exists(path) then
    notify("file drop: " .. name .. " already exists", true)
    return
  end

  local proxy = fs.get(path)
  if proxy and proxy.isReadOnly() then
    notify("file drop: cannot save " .. name .. ": filesystem is readonly", true)
    return
  end

  local handle, reason = fs.open(path, "wb")
  if not handle then
    notify("file drop: cannot save " .. name .. ": " .. tostring(reason), true)
    return
  end
  local ok, result, writeReason = pcall(handle.write, handle, data)
  local closed, closeReason = pcall(handle.close, handle)
  if not ok or not result or not closed then
    fs.remove(path)
    notify("file drop: cannot save " .. name .. ": " .. tostring(writeReason or closeReason or result), true)
  else
    notify("file drop: saved " .. path)
  end
end)
