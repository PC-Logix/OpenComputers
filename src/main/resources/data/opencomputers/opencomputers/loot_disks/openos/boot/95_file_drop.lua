local event = require("event")
local fs = require("filesystem")
local shell = require("shell")

-- file_drop(screenAddress, name, bytes) is also available to other operating systems.
event.listen("file_drop", function(_, _, name, data)
  if type(name) ~= "string" or name == "" or name == "." or name == ".." or
     name:find("[/\\:%c]") or type(data) ~= "string" then
    return
  end

  local path = fs.concat(shell.getWorkingDirectory(), name)
  if fs.exists(path) then
    io.stderr:write("file drop: " .. name .. " already exists\n")
    return
  end

  local handle, reason = fs.open(path, "wb")
  if not handle then
    io.stderr:write("file drop: " .. name .. ": " .. tostring(reason) .. "\n")
    return
  end
  local ok, result, writeReason = pcall(handle.write, handle, data)
  local closed, closeReason = pcall(handle.close, handle)
  if not ok or not result or not closed then
    fs.remove(path)
    io.stderr:write("file drop: " .. name .. ": " .. tostring(writeReason or closeReason or result) .. "\n")
  else
    io.write("file drop: saved " .. path .. "\n")
  end
end)
