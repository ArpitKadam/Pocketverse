# Pocketverse cheat pack for RPG Maker XP, VX and VX Ace games (mkxp-z). Generated; see docs/architecture/SCRIPT_CHEATS.md.
# Reads the command file the app writes and applies the cheats from inside the game's own frame loop.
module PvCheats
  COMMANDS = '@COMMANDS@'
  STATUS = '@STATUS@'
  VERSION = @RGSS@
  POLL_FRAMES = 20

  @frame = 0
  @revision = -1
  @cheats = []
  @done = {}
  @results = {}
  @dirty = true

  class << self
    # Called after every Graphics.update. Never lets an error reach the game.
    def tick
      @frame += 1
      return unless @frame % POLL_FRAMES == 0
      reload
      apply
      write_status if @dirty
    rescue StandardError, ScriptError => e
      System.puts("pv-cheats: tick failed: #{e.class}: #{e.message}") rescue nil
    end

    def unescape(s)
      s.gsub('%09', "\t").gsub('%0A', "\n").gsub('%0D', "\r").gsub('%25', '%')
    end

    def reload
      return unless File.file?(COMMANDS)
      lines = File.read(COMMANDS).split("\n")
      return unless lines.first == "pvcheats\t1"
      rev = nil
      list = []
      lines.each do |line|
        f = line.split("\t", -1)
        if f[0] == 'revision'
          rev = f[1].to_i
        elsif f[0] == 'cheat' && f.size >= 6
          list << { id: unescape(f[1]), kind: f[2], mode: f[3], a: unescape(f[4]), b: unescape(f[5]) }
        end
      end
      return if rev.nil? || rev == @revision
      @revision = rev
      @cheats = list
      ids = list.map { |c| c[:id] }
      @done.delete_if { |id, _| !ids.include?(id) }
      @results.delete_if { |id, _| !ids.include?(id) }
      @dirty = true
    end

    def apply
      @cheats.each do |c|
        next if c[:mode] == 'once' && @done[c[:id]]
        state, message = run(c)
        @done[c[:id]] = true if state == 'ok' && c[:mode] == 'once'
        record(c[:id], state, message)
      end
    end

    def record(id, state, message)
      new = [state, message]
      return if @results[id] == new
      @results[id] = new
      @dirty = true
    end

    def run(c)
      a = c[:a]
      b = c[:b]
      case c[:kind]
      when 'switch'
        return ['wait', 'no game data yet'] unless $game_switches
        $game_switches[a.to_i] = (b == '1')
      when 'variable'
        return ['wait', 'no game data yet'] unless $game_variables
        $game_variables[a.to_i] = b.to_i
      when 'gold'
        return ['wait', 'no party yet'] unless $game_party
        amount = a.to_i
        if c[:mode] == 'once'
          $game_party.gain_gold(amount)
        elsif $game_party.gold < amount
          $game_party.gain_gold(amount - $game_party.gold)
        end
      when 'item'
        return ['wait', 'no party yet'] unless $game_party
        item = VERSION == 1 ? a.to_i : $data_items[a.to_i]
        return ['error', "no item #{a}"] if item.nil?
        count = b.to_i
        if c[:mode] == 'once'
          $game_party.gain_item(item, count)
        else
          have = $game_party.item_number(item)
          $game_party.gain_item(item, count - have) if have < count
        end
      when 'heal'
        return ['wait', 'no party yet'] unless $game_party
        if VERSION == 1
          $game_party.actors.each { |m| m.hp = m.maxhp; m.sp = m.maxsp }
        else
          $game_party.members.each { |m| m.recover_all }
        end
      when 'ruby'
        # Deliberate: this cheat kind runs Ruby the player typed for their own game on their own device. The command
        # file sits in the game's app-private folder, written only by the app.
        eval(a, TOPLEVEL_BINDING)
      else
        return ['error', "unknown kind #{c[:kind]}"]
      end
      ['ok', '']
    rescue StandardError, ScriptError => e
      ['error', "#{e.class}: #{e.message}".gsub(/[\t\r\n]/, ' ')[0, 200]]
    end

    def write_status
      out = "revision\t#{@revision}\n"
      @results.each { |id, (state, message)| out << "result\t#{id.gsub('%', '%25').gsub("\t", '%09')}\t#{state}\t#{message.gsub('%', '%25')}\n" }
      File.write(STATUS, out)
      @dirty = false
    rescue StandardError
      @dirty = false
    end
  end
end

module Graphics
  class << self
    unless method_defined?(:pv_cheats_update)
      alias_method :pv_cheats_update, :update
      def update(*args)
        result = pv_cheats_update(*args)
        PvCheats.tick
        result
      end
    end
  end
end
