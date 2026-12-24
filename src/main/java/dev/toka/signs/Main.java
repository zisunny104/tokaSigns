package dev.toka.signs;

import cn.nukkit.Player;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.command.*;
import cn.nukkit.command.data.CommandParameter;
import dev.toka.storage.*;
import dev.toka.i18n.Messages;
import java.util.*;

public final class Main extends PluginBase implements cn.nukkit.event.Listener {
    public enum Decision { ALLOW,DENY,UNAVAILABLE }
    public interface Policy { Decision authorize(Player player,SignRegistry.SignRecord sign,String operation); }
    public interface Action { boolean execute(Player player,SignRegistry.SignRecord sign); }
    public interface Definition { String[] prepare(Player player,SignRegistry.SignRecord sign,String[] lines); default String[] prepareRefresh(Player player,SignRegistry.SignRecord sign,String[] lines){return prepare(player,sign,lines);} }
    /** Optional business data source. Presentation and legacy sign wording stay in tokaSigns. */
    public interface DisplayDataProvider { String resolve(Player player,SignRegistry.SignRecord sign); }
    private static Main instance;
    private SignRegistry registry;
    private ManageWindow manager;
    private Boards boards;
    Boards boards(){return boards;}
    private SignMaintenance maintenance;
    private OrphanCleaner cleaner;
    private SignKinds kinds;
    SignKinds kinds(){return kinds;}
    private Messages messages;
    private Policy policy;
    private String policyOwner;
    private final Map<Integer,Action> actions=new HashMap<>();
    private final Map<Integer,Definition> definitions=new HashMap<>();
    private final Map<Integer,Integer> codeLines=new HashMap<>();
    private final Map<Integer,DisplayDataProvider> displayDataProviders=new HashMap<>();
        private StatusFile statusFile;

    private java.util.Map<String, Object> statusFields() {
        var m = new java.util.LinkedHashMap<String, Object>();
        m.put("online", getServer().getOnlinePlayers().size());
        m.put("signs", registry == null ? 0 : registry.records().size());
        m.put("maintenanceRunning", maintenanceRunning());
        return m;
    }

public void onEnable(){
        statusFile = StatusFile.start(this, this::statusFields);
        saveDefaultConfig();
        boards=new Boards(new java.io.File(getDataFolder(),"boards.yml"));
        messages=new Messages(getClass().getClassLoader(),getDataFolder().toPath(),getConfig().getString("language","zh-TW"),line->getLogger().warning(line));
        registerCommand("sign", null, messages.text("registration.sign.description"), messages.text("registration.sign.usage"), "signs");
        try{
            var backend=Backend.valueOf(getConfig().getString("storage.backend","sqlite").toUpperCase(Locale.ROOT));
            registry=new SignRegistry(new StoreConfig(backend,getDataFolder().toPath().resolve("storage").resolve(backend.name().toLowerCase(Locale.ROOT)),1),error->getLogger().warning(messages.text("log.saveFailed",error.getClass().getSimpleName())));
            kinds=new SignKinds(getDataFolder().toPath().resolve("types.yml"));
            actions.put(41,(p,r)->true);definitions.put(41,(p,r,lines)->statusLines());actions.put(Marquee.TYPE,(p,r)->true);definitions.put(Marquee.TYPE,(p,r,lines)->marqueeLines(r));
            maintenance=new SignMaintenance(this);cleaner=new OrphanCleaner(this);
            getServer().getScheduler().scheduleRepeatingTask(this,new cn.nukkit.scheduler.Task(){public void onRun(int tick){maintenance.tick();cleaner.tick();}},1);
            instance=this;LandPortalIntegration.connect(this);var signEvents=new SignEvents(this);getServer().getPluginManager().registerEvents(signEvents,this);manager=new ManageWindow(this,signEvents);getServer().getPluginManager().registerEvents(manager,this);getServer().getPluginManager().registerEvents(this,this);configureCommandSuggestions();
            getServer().getScheduler().scheduleRepeatingTask(this,new cn.nukkit.scheduler.Task(){public void onRun(int tick){updateStatusSigns();}},25);
            getServer().getScheduler().scheduleRepeatingTask(this,new cn.nukkit.scheduler.Task(){public void onRun(int tick){updateMarquees(tick);}},1);
            getLogger().info(messages.text("log.loaded",registry.records().size()));
            // A hand edit of boards.yml is picked up without /sign reload.
            getServer().getScheduler().scheduleRepeatingTask(this,new cn.nukkit.scheduler.Task(){public void onRun(int tick){if(boards.changedOnDisk()){boards.load();configureCommandSuggestions();getLogger().info("§bboards.yml §a已重新讀取，共 §a"+boards.names().size()+" §b面");}}},100);
        }catch(Exception error){getLogger().error(messages.text("log.storageFailed"));throw new IllegalStateException("Sign storage could not be loaded; keep the original data",error);}
    }
    com.google.gson.JsonObject inspect(int id,CommandSender actor,boolean refresh){return maintenance.inspect(id,actor,refresh,false);}
    boolean maintenanceRunning(){return maintenance!=null&&maintenance.running();}
    OrphanCleaner cleaner(){return cleaner;}
    /** /sign boards list|show|add|line|time|remove: the same data as the board window, usable from the console. */
    private void boardsCommand(CommandSender sender,String[] args){
        String sub=args.length>1?args[1].toLowerCase(Locale.ROOT):"list";
        String name=args.length>2?boards.names().stream().filter(n->n.equalsIgnoreCase(args[2])).findFirst().orElse(args[2]):null;
        var board=boards.get(name);
        switch(sub){
            case "list"->{
                if(boards.names().isEmpty())sender.sendMessage(messages.text("bcmd.none"));
                for(String n:boards.names()){var b=boards.get(n);sender.sendMessage(messages.text("bcmd.line",n,b.from().isEmpty()?"-":b.from()+"-"+b.to(),b.lines().size()));}
            }
            case "show"->{
                if(board==null){sender.sendMessage(messages.text("bcmd.nosuch",String.valueOf(name)));return;}
                for(int k=0;k<board.lines().size();k++)sender.sendMessage(messages.text("bcmd.row",k+1,board.lines().get(k)));
            }
            case "add"->{
                if(!Boards.validName(name)||board!=null){sender.sendMessage(messages.text("bcmd.badName",String.valueOf(name)));return;}
                boards.put(name,new Boards.Board(java.util.List.of("","","",""),"",""));
                sender.sendMessage(messages.text("bcmd.added",name));configureCommandSuggestions();
            }
            case "remove","delete"->{
                if(board==null){sender.sendMessage(messages.text("bcmd.nosuch",String.valueOf(name)));return;}
                boards.remove(name);sender.sendMessage(messages.text("bcmd.removed",name));configureCommandSuggestions();
            }
            case "line"->{
                if(board==null||args.length<4){sender.sendMessage(messages.text(board==null?"bcmd.nosuch":"bcmd.usage",String.valueOf(name)));return;}
                int index;try{index=Integer.parseInt(args[3]);}catch(NumberFormatException e){sender.sendMessage(messages.text("bcmd.usage"));return;}
                var lines=new ArrayList<>(board.lines());
                if(index<1||index>lines.size()+1||index>8){sender.sendMessage(messages.text("bcmd.badLine",lines.size()));return;}
                String text=String.join(" ",java.util.Arrays.copyOfRange(args,4,args.length));
                if(index>lines.size())lines.add(text);else lines.set(index-1,text);
                boards.put(name,new Boards.Board(lines,board.from(),board.to()));sender.sendMessage(messages.text("bcmd.saved",name));
            }
            case "time"->{
                if(board==null||args.length<5){sender.sendMessage(messages.text(board==null?"bcmd.nosuch":"bcmd.usage",String.valueOf(name)));return;}
                String from=args[3].equals("-")?"":args[3],to=args[4].equals("-")?"":args[4];
                if(!Boards.validTime(from)||!Boards.validTime(to)||from.isEmpty()!=to.isEmpty()){sender.sendMessage(messages.text("bcmd.badTime"));return;}
                boards.put(name,new Boards.Board(board.lines(),from,to));sender.sendMessage(messages.text("bcmd.saved",name));
            }
            default->sender.sendMessage(messages.text("bcmd.usage"));
        }
    }
    private void configureCommandSuggestions(){
        var command=getCommand("sign");
        if(command==null){getLogger().warning(messages.text("log.noCommand"));return;}
        var names=new ArrayList<String>();
        for(var entry:SignTypeSelector.NAMES.entrySet())if(hasDefinition(entry.getKey()))names.add(entry.getValue());
        var repairNames=new ArrayList<String>(List.of("all"));repairNames.addAll(names);
        cn.nukkit.command.Command registered=(cn.nukkit.command.Command)command;
        // Built aside and swapped in whole: the network thread encodes the command list at any moment, and a half-built map made its enum references dangle.
        var next=new java.util.HashMap<String,CommandParameter[]>();
        next.put("default",new CommandParameter[]{
            CommandParameter.newEnum("action",new cn.nukkit.command.data.CommandEnum("TokaSignsAction",new String[]{"help","menu","admin","boards","status","edit","copy","paste","set","cancel","inspect","check","refresh","repair","jobs","reload"})),
            CommandParameter.newType("arguments",true,cn.nukkit.command.data.CommandParamType.RAWTEXT)
        });
        next.put("help",new CommandParameter[]{CommandParameter.newEnum("action",new cn.nukkit.command.data.CommandEnum("TokaSignsHelpPage","help")),CommandParameter.newType("page",true,cn.nukkit.command.data.CommandParamType.INT)});
        next.put("jobs-cancel",new CommandParameter[]{CommandParameter.newEnum("action",new cn.nukkit.command.data.CommandEnum("TokaSignsJobs",new String[]{"jobs"})),CommandParameter.newEnum("operation",new cn.nukkit.command.data.CommandEnum("TokaSignsJobsAction",new String[]{"cancel"}))});
        next.put("inspect",new CommandParameter[]{CommandParameter.newEnum("action",new cn.nukkit.command.data.CommandEnum("TokaSignsInspect",new String[]{"inspect"})),CommandParameter.newType("id",cn.nukkit.command.data.CommandParamType.INT),CommandParameter.newEnum("force",true,new cn.nukkit.command.data.CommandEnum("TokaSignsForce",new String[]{"--force"}))});
        next.put("maintenance",new CommandParameter[]{CommandParameter.newEnum("action",new cn.nukkit.command.data.CommandEnum("TokaSignsMaintenance",new String[]{"check","refresh"})),CommandParameter.newEnum("target",new cn.nukkit.command.data.CommandEnum("TokaSignsTarget",new String[]{"all"})),CommandParameter.newEnum("force",true,new cn.nukkit.command.data.CommandEnum("TokaSignsForce",new String[]{"--force"}))});
        next.put("repair",new CommandParameter[]{CommandParameter.newEnum("action",new cn.nukkit.command.data.CommandEnum("TokaSignsRepair",new String[]{"repair"})),CommandParameter.newEnum("type",new cn.nukkit.command.data.CommandEnum("TokaSignsType",repairNames.toArray(new String[0]))),CommandParameter.newEnum("force",true,new cn.nukkit.command.data.CommandEnum("TokaSignsForce",new String[]{"--force"}))});
        next.put("set-id",new CommandParameter[]{CommandParameter.newEnum("action",new cn.nukkit.command.data.CommandEnum("TokaSignsSet",new String[]{"set"})),CommandParameter.newType("type",cn.nukkit.command.data.CommandParamType.INT),CommandParameter.newType("code",cn.nukkit.command.data.CommandParamType.STRING)});
        if(!names.isEmpty())next.put("set",new CommandParameter[]{CommandParameter.newEnum("action",new cn.nukkit.command.data.CommandEnum("TokaSignsSet",new String[]{"set"})),CommandParameter.newEnum("type",new cn.nukkit.command.data.CommandEnum("TokaSignsSetType",names.toArray(new String[0]))),CommandParameter.newType("code",cn.nukkit.command.data.CommandParamType.STRING)});
        var boardNames=boards.names().stream().map(n->n.toLowerCase(Locale.ROOT)).distinct().sorted().toArray(String[]::new);
        var boardWord=CommandParameter.newEnum("action",new cn.nukkit.command.data.CommandEnum("TokaSignsBoards",new String[]{"boards"}));
        next.put("boards-list",new CommandParameter[]{boardWord,CommandParameter.newEnum("do",new cn.nukkit.command.data.CommandEnum("TokaSignsBoardsList",new String[]{"list"}))});
        next.put("boards-add",new CommandParameter[]{boardWord,CommandParameter.newEnum("do",new cn.nukkit.command.data.CommandEnum("TokaSignsBoardsAdd",new String[]{"add"})),CommandParameter.newType("name",cn.nukkit.command.data.CommandParamType.STRING)});
        if(boardNames.length>0){
            var pick=CommandParameter.newEnum("name",new cn.nukkit.command.data.CommandEnum("TokaSignsBoardNames",boardNames));
            next.put("boards-one",new CommandParameter[]{boardWord,CommandParameter.newEnum("do",new cn.nukkit.command.data.CommandEnum("TokaSignsBoardsOne",new String[]{"show","delete"})),pick});
            next.put("boards-line",new CommandParameter[]{boardWord,CommandParameter.newEnum("do",new cn.nukkit.command.data.CommandEnum("TokaSignsBoardsLine",new String[]{"line"})),pick,CommandParameter.newType("line",cn.nukkit.command.data.CommandParamType.INT),CommandParameter.newType("text",true,cn.nukkit.command.data.CommandParamType.RAWTEXT)});
            next.put("boards-time",new CommandParameter[]{boardWord,CommandParameter.newEnum("do",new cn.nukkit.command.data.CommandEnum("TokaSignsBoardsTime",new String[]{"time"})),pick,CommandParameter.newType("from",cn.nukkit.command.data.CommandParamType.STRING),CommandParameter.newType("to",cn.nukkit.command.data.CommandParamType.STRING)});
        }
        registered.setCommandParameters(next);
        // Plugin reloads do not automatically refresh Bedrock's cached command list.
        getServer().getScheduler().scheduleTask(this,new cn.nukkit.scheduler.Task(){
            public void onRun(int tick){
                for(Player player:getServer().getOnlinePlayers().values())player.sendCommandData();
            }
        });
    }
    private boolean refreshQueued;
    /** Providers register at different times; one refresh after the burst rebuilds the type words and resends the command list. */
    private void queueCommandRefresh(){
        if(refreshQueued||!isEnabled())return;
        refreshQueued=true;
        getServer().getScheduler().scheduleTask(this,()->{refreshQueued=false;if(isEnabled())configureCommandSuggestions();});
    }
    @cn.nukkit.event.EventHandler public void onPluginEnabled(cn.nukkit.event.plugin.PluginEnableEvent event){
        String name=event.getPlugin().getName();
        if(name.equals("tokaPortal")||name.equals("tokaLand")||name.equals("tokaRegions"))reconnectIntegrations();
    }
    @cn.nukkit.event.EventHandler public void onPluginDisabled(cn.nukkit.event.plugin.PluginDisableEvent event){
        String name=event.getPlugin().getName();
        if(name.equals("tokaPortal")||name.equals("tokaLand")||name.equals("tokaRegions"))LandPortalIntegration.close(this);
        for(var kind:kinds.owned(event.getPlugin()))drop(kind);
    }
    /** Runs on the next tick so the plugin that just enabled has finished its own start. */
    private void reconnectIntegrations(){
        getServer().getScheduler().scheduleTask(this,()->{if(!isEnabled())return;LandPortalIntegration.connect(this);queueCommandRefresh();});
    }
    private final WarnOnce warned=new WarnOnce();
    private void reloadSettings(){
        reloadConfig();boards.load();configureCommandSuggestions();warned.clear();if(cleaner!=null)cleaner.reset();
        messages.language(getConfig().getString("language","zh-TW"));
        LandPortalIntegration.close(this);LandPortalIntegration.connect(this);
        configureCommandSuggestions();
    }
    private static Main service(){
        if(instance==null||!instance.isEnabled())throw new IllegalStateException("tokaSigns unavailable");
        if(!instance.getServer().isPrimaryThread())throw new IllegalStateException("Sign API requires server thread");
        return instance;
    }
    public static SignRegistry getRegistry(){return service().registry;}
    // API: other plugins, see README
    public static void registerPolicy(String owner,Policy policy){
        Main main=service();if(owner==null||owner.isBlank())throw new IllegalArgumentException("owner");
        if(main.policyOwner!=null&&!main.policyOwner.equals(owner))throw new IllegalStateException("A policy provider already exists");
        main.policyOwner=owner;main.policy=Objects.requireNonNull(policy);
    }
    public static void unregisterPolicy(String owner){Main m=service();if(Objects.equals(m.policyOwner,owner)){m.policyOwner=null;m.policy=null;}}
    public static void registerAction(int type,Action action){if(service().actions.putIfAbsent(type,Objects.requireNonNull(action))!=null)throw new IllegalStateException("Handler already registered");service().queueCommandRefresh();}
    public static void unregisterAction(int type){service().actions.remove(type);service().queueCommandRefresh();}
    // API: other plugins, see README
    /** For a type whose code takes more than line 2: how many lines after the first it reads, 1 to 3. They are joined with commas into the code. */
    public static void registerCodeLines(int type,int lines){if(lines<1||lines>3)throw new IllegalArgumentException("lines");service().codeLines.put(type,lines);}
    public static void unregisterCodeLines(int type){service().codeLines.remove(type);}
    int codeLines(int type){return codeLines.getOrDefault(type,1);}
    public static void registerDefinition(int type,Definition definition){if(service().definitions.putIfAbsent(type,Objects.requireNonNull(definition))!=null)throw new IllegalStateException("Definition already registered");service().queueCommandRefresh();}
    public static void unregisterDefinition(int type){service().definitions.remove(type);service().queueCommandRefresh();}
    // API: other plugins, see README
    /**
     * Adds a sign kind, written on the first line as the keyword (2 to 16 of a-z, 0-9 and _, a letter first). The type ID
     * returned stays the same for the keyword for good; register the action, definition and code lines for it as for any
     * other type. Calling it again from the same plugin changes the texts. Ends by itself when the plugin is disabled.
     */
    public static int registerType(cn.nukkit.plugin.Plugin owner,String keyword,String name,String guide){
        Main main=service();var taken=new HashSet<Integer>();
        for(var sign:main.registry.records())taken.add(sign.type());
        int type=main.kinds.add(owner,keyword,name,guide,taken).type();
        main.getServer().getPluginManager().addPermission(new cn.nukkit.permission.Permission("tokaSigns.type."+type,name,cn.nukkit.permission.Permission.DEFAULT_OP));
        main.queueCommandRefresh();
        return type;
    }
    /** Takes back a kind with its action, definition and code lines; its signs stay and do nothing. */
    public static void unregisterType(cn.nukkit.plugin.Plugin owner,String keyword){
        Main main=service();
        for(var kind:main.kinds.owned(owner))if(kind.keyword().equals(keyword))main.drop(kind);
    }
    private void drop(SignKinds.Kind kind){
        kinds.remove(kind);actions.remove(kind.type());definitions.remove(kind.type());codeLines.remove(kind.type());
        getServer().getPluginManager().removePermission("tokaSigns.type."+kind.type());
        queueCommandRefresh();
    }
    public static void registerDisplayDataProvider(int type,DisplayDataProvider provider){
        Main main=service();if(!SignTextFormatter.supports(type)||type==33)throw new IllegalArgumentException("No external display data is used for type "+type);
        if(main.displayDataProviders.putIfAbsent(type,Objects.requireNonNull(provider))!=null)throw new IllegalStateException("Display data provider already registered");
        main.queueCommandRefresh();
    }
    public static void unregisterDisplayDataProvider(int type){service().displayDataProviders.remove(type);service().queueCommandRefresh();}
    boolean ownsEvents(){return getConfig().getBoolean("actions.enabled",true);}
    boolean allowed(Player p,SignRegistry.SignRecord sign,String operation){
        if(!operation.equals("activate")&&!permits(p,operation.equals("create")?"set":operation))return false;
        // the permission above is the rule when no policy is registered; a policy can only add restrictions
        try{return policy==null||policy.authorize(p,sign,operation)==Decision.ALLOW;}
        catch(Exception|LinkageError error){getLogger().warning(tr("log.policyFailed",error.getClass().getSimpleName()));return false;}
    }
    private String[] format(SignRegistry.SignRecord r,Player p){
        if(!SignTextFormatter.supports(r.type()))return null;
        if(r.type()==33)return SignTextFormatter.format(r,null);
        var provider=displayDataProviders.get(r.type());
        if(provider!=null){String json=provider.resolve(p,r);return json==null?null:SignTextFormatter.format(r,com.google.gson.JsonParser.parseString(json).getAsJsonObject());}
        // Compatibility for third-party providers using the former formatted-lines API.
        var legacy=definitions.get(r.type());return legacy==null?null:legacy.prepare(p,r,new String[]{"",r.code(),"",r.info()});
    }
    String[] prepare(Player p,SignRegistry.SignRecord r,String[] lines){String[] canonical=format(r,p);if(canonical!=null)return canonical;var d=definitions.get(r.type());return d==null?null:d.prepare(p,r,lines);}
    String[] prepareRefresh(Player p,SignRegistry.SignRecord r,String[] lines){String[] canonical=format(r,p);if(canonical!=null)return canonical;var d=definitions.get(r.type());return d==null?null:d.prepareRefresh(p,r,lines);}
    /** What the face of this sign should read now, or null when the sign has nothing to show. For plugins that check a sign before acting on it. */
    public static String[] currentText(Player player,SignRegistry.SignRecord sign){
        return service().prepareRefresh(player,sign,new String[]{"",sign.code()==null?"":sign.code(),"",""});
    }
    public static boolean activate(Player player,SignRegistry.SignRecord sign){
        Main m=service();if(!m.ownsEvents()||!m.allowed(player,sign,"activate"))return false;
        Action a=m.actions.get(sign.type());return a!=null&&a.execute(player,sign);
    }
    boolean hasDefinition(int type){if(type==12&&!ownsEvents())return false;return type==41||type==Marquee.TYPE||type==33||displayDataProviders.containsKey(type)||definitions.containsKey(type);}
    /** Single-record inspection; force may synchronously load one existing chunk. Prefer jobs for bulk work. */
    public static String inspectSign(int id,CommandSender actor,boolean force){
        Main m=service();if(!permits(actor,"inspect"))throw new IllegalArgumentException(tr("err.ex.noInspectPermission"));
        return m.maintenance.inspect(id,actor,false,force).toString();
    }
    public static long startMaintenance(String mode,Integer id,CommandSender actor,boolean force){return startMaintenance(mode,id,null,actor,force);}
    public static long startMaintenance(String mode,Integer id,Integer type,CommandSender actor,boolean force){return service().maintenance.start(mode,id,type,actor,force);}
    public static String maintenanceStatus(CommandSender actor){if(!permits(actor,"jobs"))throw new IllegalArgumentException(tr("err.ex.noJobsPermission"));return service().maintenance.status();}
    public static boolean cancelMaintenance(CommandSender actor){if(!permits(actor,"jobs.cancel"))throw new IllegalArgumentException(tr("err.ex.noCancelPermission"));return service().maintenance.cancel();}
    static String tr(String key,Object... args){return instance==null||instance.messages==null?key:instance.messages.text(key,args);}
    private String yesNo(boolean value){return messages.text(value?"status.yes":"status.no");}
    String statusReport(){return messages.text("msg.status",registry.records().size(),yesNo(ownsEvents()),policyOwner==null?messages.text("status.notReady"):policyOwner);}
    private void reply(CommandSender sender,String text){sender.sendMessage(messages.text("msg.reply",text));}
    static boolean permits(CommandSender sender,String operation){return sender.hasPermission("tokaSigns.admin")||sender.hasPermission("tokaSigns."+operation);}
    boolean canDefine(Player p,int type){return permits(p,"type."+type)&&hasDefinition(type);}
    public boolean onCommand(CommandSender sender,Command command,String label,String[] args){
        if (args.length == 0) {
            sender.sendMessage(messages.text("entry.description"));
            if (sender instanceof cn.nukkit.Player && (permits(sender,"guide"))) sender.sendMessage(messages.text("entry.menu"));
            sender.sendMessage(messages.text("entry.help"));
            if (sender instanceof cn.nukkit.Player && (permits(sender,"manage"))) sender.sendMessage(messages.text("entry.admin"));
            return true;
        }
        String op=args.length==0?"help":args[0].toLowerCase(Locale.ROOT);if(op.equals("fix"))op="repair";if(statusFile!=null)statusFile.work(op);
        if(!Set.of("help","guide","menu","admin","boards","status","edit","copy","paste","set","cancel","inspect","check","refresh","repair","jobs","reload").contains(op)){sender.sendMessage(messages.text("err.unknownCommand"));return true;}
        if(!permits(sender,op.equals("admin")?"manage":op.equals("menu")?"guide":op)){sender.sendMessage(messages.text("err.noPermission"));return true;}
        if(op.equals("boards")&&(args.length>1||!(sender instanceof Player))){boardsCommand(sender,args);return true;}
        if(Set.of("inspect","check","refresh","repair","jobs").contains(op)){
            try{
                if(op.equals("jobs")){
                    if(args.length==2&&args[1].equalsIgnoreCase("cancel")){sender.sendMessage(messages.text("msg.jobCancelResult",yesNo(cancelMaintenance(sender))));return true;}
                    if(args.length!=1)throw new IllegalArgumentException(messages.text("err.usage",messages.text("cmd.sign.usageJobs")));
                    var report=com.google.gson.JsonParser.parseString(maintenanceStatus(sender)).getAsJsonObject();
                    var samples=report.remove("samples");reply(sender,report.toString());
                    if(samples!=null)for(var sample:samples.getAsJsonArray()){var entry=sample.getAsJsonObject();sender.sendMessage(messages.text("msg.jobSample",entry.get("id"),entry.get("status").getAsString()));}return true;
                }
                if(args.length<2||args.length>3||(args.length==3&&!args[2].equals("--force")))throw new IllegalArgumentException(messages.text("err.usage",op.equals("inspect")?messages.text("cmd.sign.usageInspect"):op.equals("repair")?messages.text("cmd.sign.usageRepair"):messages.text("cmd.sign.usageMaint",op)));
                Integer id=null,type=null;if(op.equals("repair")){type=SignTypeSelector.parse(args[1]);}else if(!args[1].equalsIgnoreCase("all")||op.equals("inspect")){try{id=Integer.valueOf(args[1]);}catch(NumberFormatException e){throw new IllegalArgumentException(messages.text("err.ex.badId"));}if(id<0)throw new IllegalArgumentException(messages.text("err.ex.badId"));}
                boolean force=args.length==3;
                if(op.equals("inspect")){reply(sender,inspectSign(id,sender,force));return true;}
                sender.sendMessage(messages.text("msg.jobQueued",startMaintenance(op,id,type,sender,force)));
            }catch(IllegalArgumentException|IllegalStateException e){reply(sender,e.getMessage());}return true;
        }
        if(op.equals("help")){if(args.length>2){sender.sendMessage(messages.text("entry.help"));return true;}sendHelp(sender,args.length>1?args[1]:null);return true;}
        if(!op.equals("set")&&args.length>1){sender.sendMessage(messages.text("err.noExtraArgs"));return true;}

        if(op.equals("reload")){reloadSettings();sender.sendMessage(messages.text("msg.reloaded"));return true;}
        if(op.equals("status")){sender.sendMessage(statusReport());return true;}
        if(!(sender instanceof Player p)){sender.sendMessage(messages.text("err.playerOnly"));return true;}
        if(op.equals("guide")||op.equals("menu")){manager.guideWindow.open(p);return true;}
        if(op.equals("admin")){manager.list(p,ManageWindow.Filter.ALL,0);return true;}
        if(op.equals("boards")){manager.boardWindow.list(p);return true;}
        if(op.equals("cancel")){SignEvents.cancel(p);sender.sendMessage(messages.text("msg.cancelled"));return true;}
        if(!ownsEvents()){sender.sendMessage(messages.text("err.eventsNotOwned"));return true;}
        if(op.equals("set")){
            if(args.length==1){SignEvents.openSetWindow(this,p);return true;}
            if(args.length!=3){sender.sendMessage(messages.text("err.usage",messages.text("cmd.sign.usageSet")));return true;}
            SignEvents.setDefinitionMode(p,args[1],args[2]);return true;
        }
        SignEvents.setMode(p,op);return true;
    }
    /** Lines of help.sign look like "tag|text"; the tag decides who sees the line (see lang/zh-TW.yml). */
    private void sendHelp(CommandSender sender,String requested){
        List<String> lines=new ArrayList<>();int afterTypes=0;
        var types=new TreeSet<Integer>(definitions.keySet());types.addAll(displayDataProviders.keySet());types.add(33);
        types.removeIf(type->!hasDefinition(type)||!permits(sender,"type."+type));
        for(String line:messages.lines("help.sign",types)){
            int bar=line.indexOf('|');if(bar<0){lines.add(line);continue;}
            String tag=line.substring(0,bar);boolean playerOnly=tag.startsWith("p:");if(playerOnly)tag=tag.substring(2);
            if(playerOnly&&!(sender instanceof Player))continue;
            boolean show;
            if(tag.equals("*"))show=true;
            else if(tag.startsWith("type.")){
                int type;try{type=Integer.parseInt(tag.substring(5));}catch(NumberFormatException e){continue;}
                show=permits(sender,"set")&&hasDefinition(type)&&permits(sender,tag);
                afterTypes=lines.size()+(show?1:0);
            }else show=permits(sender,tag);
            if(show)lines.add(line.substring(bar+1));
        }
        if(kinds!=null&&permits(sender,"set"))for(var kind:kinds.all())
            if(types.contains(kind.type()))lines.add(afterTypes++,messages.text("help.kind",kind.keyword(),kind.name()));
        if(!lines.isEmpty())sender.sendMessage(lines.removeFirst());
        var page=dev.toka.i18n.Pager.of(lines,6,dev.toka.i18n.Pager.parse(requested,1));
        page.lines().forEach(sender::sendMessage);
        sender.sendMessage(messages.text("entry.page",page.page(),page.pages()));
    }
    boolean glowEnabled(){return getConfig().getBoolean("signs.glow",true);}
    void applyGlow(cn.nukkit.blockentity.BlockEntitySign sign){sign.setGlowing(glowEnabled());sign.spawnToAll();}
    void applySignText(cn.nukkit.blockentity.BlockEntitySign sign,String[] lines){sign.setGlowing(glowEnabled());sign.setText(lines);sign.spawnToAll();}
    private String[] statusLines(){
        var configured=getConfig().getStringList("status-sign.lines");
        if(configured.isEmpty())configured=java.util.List.of(messages.text("ui.statusSign.title"),messages.text("ui.statusSign.tps","{tps}"),messages.text("ui.statusSign.load","{load}"),messages.text("ui.statusSign.net","{up}","{down}"));
        return StatusText.render(configured,statusValues());
    }
    private StatusText.Values statusValues(){
        var server=getServer();var runtime=Runtime.getRuntime();
        return new StatusText.Values(server.getTicksPerSecondAverage(),server.getTickUsageAverage()*100,
                server.getNetwork().getUpload()/1024,server.getNetwork().getDownload()/1024,server.getOnlinePlayers().size(),server.getMaxPlayers(),
                server.getOnlinePlayers().values().stream().mapToLong(cn.nukkit.Player::getPing).average().orElse(0),
                runtime.totalMemory()-runtime.freeMemory(),runtime.maxMemory(),java.lang.management.ManagementFactory.getRuntimeMXBean().getUptime());
    }
    private long marqueeStep;
    private void updateMarquees(int tick){
        if(!ownsEvents()||tick%Math.max(4,Math.min(100,getConfig().getInt("marquee.interval-ticks",10)))!=0)return;
        marqueeStep++;
        // Taken once a step: every sign of a board shares them.
        var all=registry.records();var texts=new java.util.HashMap<String,java.util.List<String>>();
        for(var it=registry.maintenanceIterator();it.hasNext();){
            var r=it.next();if(r.type()!=Marquee.TYPE)continue;
            var world=getServer().getLevelByName(r.world());
            if(world==null||!world.isChunkLoaded(r.x()>>4,r.z()>>4)||world.getChunkPlayers(r.x()>>4,r.z()>>4).isEmpty())continue;
            var entity=world.getBlockEntity(new cn.nukkit.math.Vector3(r.x(),r.y(),r.z()));
            if(!(entity instanceof cn.nukkit.blockentity.BlockEntitySign sign))continue;
            try{var lines=marqueeLines(r,all,texts);if(lines!=null&&!java.util.Arrays.equals(lines,sign.getText()))applySignText(sign,lines);}
            catch(RuntimeException error){if(warned.first("marquee:"+r.id()))getLogger().warning(messages.text("log.statusUpdateFailed",r.id()));}
        }
    }
    /** The part of its board this sign shows now, or null when config.yml has no board of that name. */
    private String[] marqueeLines(SignRegistry.SignRecord r){return marqueeLines(r,registry.records(),new java.util.HashMap<>());}
    private String[] marqueeLines(SignRegistry.SignRecord r,java.util.Collection<SignRegistry.SignRecord> all,java.util.Map<String,java.util.List<String>> texts){
        var world=getServer().getLevelByName(r.world());
        if(r.code()==null||r.code().isBlank()||world==null)return null;
        var saved=boards.get(r.code());
        if(saved==null)return null;
        var board=texts.computeIfAbsent(r.code(),code->saved.shownAt(java.time.LocalTime.now())?boardLines(saved):java.util.List.<String>of());
        var here=new Marquee.Pos(r.x(),r.y(),r.z());
        int facing=facing(world,here);
        var members=new java.util.HashSet<Marquee.Pos>();
        for(var other:all)
            if(other.type()==Marquee.TYPE&&r.code().equals(other.code())&&r.world().equals(other.world())&&other.y()==r.y())
                members.add(new Marquee.Pos(other.x(),other.y(),other.z()));
        var row=Marquee.row(here,facing,pos->members.contains(pos)&&world.isChunkLoaded(pos.x()>>4,pos.z()>>4)&&facing(world,pos)==facing);
        String[] out=new String[4];
        for(int i=0;i<4;i++)out[i]=Marquee.line(i<board.size()?board.get(i):"",row.size(),marqueeStep)[row.indexOf(here)];
        return out;
    }
    /** The board's four lines with the placeholders filled in. */
    private java.util.List<String> boardLines(Boards.Board board){
        var lines=java.util.Arrays.asList(StatusText.render(board.lines(),statusValues()));
        if(board.lines().stream().anyMatch(line->line.contains("{broadcast}"))){
            String all=String.join("§r　　★　　",broadcasts());
            lines.replaceAll(line->line.replace("{broadcast}",all));
        }
        return lines;
    }
    /** The broadcasts of tokaDisplay, looked up when needed so the two plugins stay independent; empty without it. */
    private java.util.List<String> broadcasts(){
        var display=getServer().getPluginManager().getPlugin("tokaDisplay");
        if(display==null||!display.isEnabled())return java.util.List.of();
        try{
            var texts=new java.util.ArrayList<String>();
            for(Object text:(java.util.List<?>)display.getClass().getMethod("broadcasts").invoke(null))texts.add(String.valueOf(text));
            return texts;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError error){
            if(warned.first("broadcasts"))getLogger().warning(messages.text("log.broadcastUnavailable",error.getClass().getSimpleName()));
            return java.util.List.of();
        }
    }
    /** The side a sign's text faces (2 to 5), or 0 for a sign that does not line up with its neighbours. */
    private static int facing(cn.nukkit.level.Level world,Marquee.Pos pos){
        var block=world.getBlock(pos.x(),pos.y(),pos.z());
        if(block instanceof cn.nukkit.block.BlockWallSign)return block.getDamage()&7;
        if(block instanceof cn.nukkit.block.BlockSignPost)return switch(block.getDamage()){case 0->3;case 4->4;case 8->2;case 12->5;default->0;};
        return 0;
    }
    private void updateStatusSigns(){
        if(!ownsEvents())return;
        for(var it=registry.maintenanceIterator();it.hasNext();){
            var r=it.next();if(r.type()!=41)continue;
            var world=getServer().getLevelByName(r.world());
            if(world==null||!world.isChunkLoaded(r.x()>>4,r.z()>>4))continue;
            var entity=world.getBlockEntity(new cn.nukkit.math.Vector3(r.x(),r.y(),r.z()));
            if(entity instanceof cn.nukkit.blockentity.BlockEntitySign sign)try{applySignText(sign,statusLines());}catch(RuntimeException error){if(warned.first("status:"+r.id()))getLogger().warning(messages.text("log.statusUpdateFailed",r.id()));}
        }
    }
    public void onDisable(){LandPortalIntegration.close(this);if(maintenance!=null)maintenance.close();instance=null;actions.clear();definitions.clear();displayDataProviders.clear();SignTypeSelector.forget();SignEvents.clear();policy=null;if(registry!=null)try{registry.close();}catch(Exception error){getLogger().warning(messages.text("log.storageCloseFailed"));}}

    /** Commands are registered here, not in plugin.yml, so that their texts come from the language files. */
    private void registerCommand(String name, String permission, String description, String usage, String... aliases) {
        if (getCommand(name) != null) return;
        var command = new cn.nukkit.command.PluginCommand<>(name, this);
        command.setDescription(description);
        command.setUsage(usage);
        if (permission != null) command.setPermission(permission);
        if (aliases.length > 0) command.setAliases(aliases);
        getServer().getCommandMap().register(getDescription().getName(), command);
    }
}


