local shell = require("shell")
local tty = require("tty")
local text = require("text")
local sh = require("sh")

local args = shell.parse(...)

shell.prime()

if #args == 0 then
  local has_profile
  local input_handler = {hint = sh.hintHandler}
  function input_handler:fileDropNotice(message, failed)
    -- The input loop may have drawn its blinking cursor before pulling this signal.
    -- Erase it at the old position before redrawing the prompt on a new line.
    self:echo(false)
    local index = self.index
    self:move(-index)
    -- Clear using the normal terminal colors; stderr paints even empty cells red.
    io.write("\r\27[J")
    local output = failed and io.stderr or io.stdout
    output:write(message, "\n")
    io.write(sh.expand(os.getenv("PS1") or "$ "), self.data)
    self.index = self.len
    self:move(index - self.len)
  end
  while true do
    if io.stdin.tty and io.stdout.tty then
      if not has_profile then -- first time run AND interactive
        has_profile = true
        dofile("/etc/profile.lua")
      end
      if tty.getCursor() > 1 then
        io.write("\n")
      end
      io.write(sh.expand(os.getenv("PS1") or "$ "))
    end
    tty.window.cursor = input_handler
    local command = io.stdin:readLine(false)
    tty.window.cursor = nil
    if command then
      command = text.trim(command)
      if command == "exit" then
        return
      elseif command ~= "" then
        --luacheck: globals _ENV
        local result, reason = sh.execute(_ENV, command)
        if not result and reason then
          io.stderr:write(tostring(reason), "\n")
        end
      end
    elseif command == nil then -- false only means the input was interrupted
      return -- eof
    end
  end
else
  -- execute command.
  return sh.execute(...)
end
