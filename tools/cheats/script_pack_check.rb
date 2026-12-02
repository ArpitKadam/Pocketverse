# SPDX-License-Identifier: GPL-3.0-only
# Runs the RGSS cheat pack (cheats-script's rgss_pack.rb) against stand-ins for RPG Maker's globals and checks every
# cheat kind. Usage, from the repository root: ruby tools/cheats/script_pack_check.rb
# Prints PASS or FAIL per case and exits 1 if any case fails. Results: docs/cheats/SCRIPT_CONFORMANCE.md.
require 'tmpdir'

PACK = File.join(__dir__, '..', '..', 'cheats', 'cheats-script', 'src', 'main', 'resources', 'com', 'pocketverse', 'cheats', 'script', 'rgss_pack.rb')
$failures = 0

def check(name, cond)
  puts "#{cond ? 'PASS' : 'FAIL'} #{name}"
  $failures += 1 unless cond
end

class Party
  attr_accessor :gold, :items, :members
  def initialize; @gold = 10; @items = Hash.new(0); @members = [Member.new]; end
  def actors; @members; end
  def gain_gold(n); @gold += n; end
  def gain_item(i, n); @items[i] += n; end
  def item_number(i); @items[i]; end
end

class Member
  attr_accessor :hp, :sp
  attr_reader :maxhp, :maxsp
  def initialize; @hp = 1; @sp = 1; @maxhp = 100; @maxsp = 50; end
  def recover_all; @hp = @maxhp; @sp = @maxsp; end
end

module System; def self.puts(*); end; end
module Graphics; def self.update; end; end

def run_suite(version)
  dir = Dir.mktmpdir('pvpack')
  commands = File.join(dir, 'commands.txt')
  status = File.join(dir, 'status.txt')
  src = File.read(PACK).sub('@COMMANDS@', commands).sub('@STATUS@', status).sub('@RGSS@', version.to_s)
  Object.send(:remove_const, :PvCheats) if Object.const_defined?(:PvCheats)
  Object.send(:remove_const, :Graphics)
  Object.const_set(:Graphics, Module.new { def self.update; end })
  # The pack is this repository's own file, loaded the way mkxp-z loads a preload script.
  eval(src, TOPLEVEL_BINDING)

  rev = 0
  publish = lambda do |*cheats|
    rev += 1
    # The app always writes six fields (id, kind, mode, a, b), the last two empty when unused.
    File.write(commands, "pvcheats\t1\nrevision\t#{rev}\n" + cheats.map { |c| "cheat\t#{(c + [''] * (5 - c.size)).join("\t")}\n" }.join)
  end
  polls = lambda { |n = 1| (PvCheats::POLL_FRAMES * n).times { Graphics.update } }
  tag = "rgss#{version}"

  # Before the game has data (title screen): the cheat waits and nothing breaks.
  $game_switches = nil; $game_variables = nil; $game_party = nil
  publish.call(%w[sw switch once 7 1])
  polls.call
  check("#{tag} switch waits until game data exists", File.read(status).include?("result\tsw\twait"))
  $game_switches = Hash.new(false); $game_variables = Hash.new(0)
  $game_party = Party.new
  $data_items = Array.new(10) { |i| "item#{i}" }
  polls.call
  check("#{tag} switch once sets it", $game_switches[7] == true)
  check("#{tag} status reports ok", File.read(status).include?("result\tsw\tok"))
  $game_switches[7] = false
  polls.call(2)
  check("#{tag} once is not applied again", $game_switches[7] == false)
  publish.call # switched off: the list is empty
  polls.call
  publish.call(%w[sw switch once 7 1])
  polls.call
  check("#{tag} switching off and on applies once again", $game_switches[7] == true)

  publish.call(%w[sw2 switch freeze 8 1])
  polls.call
  $game_switches[8] = false
  polls.call
  check("#{tag} switch freeze reapplies", $game_switches[8] == true)

  publish.call(%w[v variable once 3 250])
  polls.call
  check("#{tag} variable once", $game_variables[3] == 250)

  publish.call(%w[g gold once 500])
  polls.call
  check("#{tag} gold once adds", $game_party.gold == 510)
  publish.call(%w[gf gold freeze 1000])
  polls.call
  check("#{tag} gold freeze tops up to the amount", $game_party.gold == 1000)
  $game_party.gold = 3
  polls.call
  check("#{tag} gold freeze tops up again after spending", $game_party.gold == 1000)

  item = version == 1 ? 2 : $data_items[2]
  publish.call(%w[i item once 2 5])
  polls.call
  check("#{tag} item once adds the count", $game_party.item_number(item) == 5)
  publish.call(%w[if item freeze 2 20])
  polls.call
  check("#{tag} item freeze keeps at least the count", $game_party.item_number(item) == 20)
  publish.call(%w[bad item once 99 1])
  version == 1 ? polls.call : polls.call
  check("#{tag} unknown item id is an error, not a crash", version == 1 || File.read(status).include?("result\tbad\terror"))

  $game_party.members.each { |m| m.hp = 1; m.sp = 1 }
  publish.call(%w[h heal once])
  polls.call
  check("#{tag} heal restores the party", $game_party.members.all? { |m| m.hp == 100 && m.sp == 50 })

  $ran = 0
  publish.call(["r", "ruby", "once", "$ran = 41 + 1", ""])
  polls.call
  check("#{tag} ruby once runs the code", $ran == 42)
  publish.call(["e", "ruby", "once", "raise 'boom'", ""])
  polls.call
  check("#{tag} ruby error is reported and the game keeps going", File.read(status).include?("result\te\terror\tRuntimeError: boom"))
  publish.call(["s", "ruby", "once", "this is not ruby (", ""])
  polls.call
  check("#{tag} ruby syntax error is reported", File.read(status).include?("result\ts\terror\tSyntaxError"))
  publish.call(%w[x unknown once 1 1])
  polls.call
  check("#{tag} unknown kind is an error", File.read(status).include?("result\tx\terror\tunknown kind unknown"))
end

run_suite(1)
run_suite(3)
puts($failures.zero? ? 'ALL PASS' : "#{$failures} FAILED")
exit($failures.zero? ? 0 : 1)
