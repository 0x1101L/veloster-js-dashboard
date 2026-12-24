package com.veloster.dashboard.engine.screen;

import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ScreenLayoutCatalog {
    public final String rootDir;
    public final Map<String,String> screens;
    private ScreenLayoutCatalog(String rootDir, Map<String,String> screens) { this.rootDir=rootDir; this.screens=Collections.unmodifiableMap(screens); }
    public static ScreenLayoutCatalog load(ScreenAssetSource source) throws IOException { return load(source,"screens"); }
    public static ScreenLayoutCatalog load(ScreenAssetSource source,String rootDir) throws IOException {
        if(source==null) throw new IllegalArgumentException("source"); ScreenAssetSource.Paths.validate(rootDir);
        Map<String,Object> data=read(source,rootDir+"/catalog.json"); ScreenJson.requireOnlyKeys(data,"schemaVersion","screens");
        if(ScreenJson.requireInt(data.get("schemaVersion"))!=1) throw new IllegalArgumentException("schemaVersion");
        Map<String,Object> entries=ScreenJson.requireObject(data.get("screens"));
        String[] ids={"shell","overview","f1","graphs","gauges","performance","pit","media_bar"};
        ScreenJson.requireOnlyKeys(entries,ids); if(entries.size()!=ids.length) throw new IllegalArgumentException("missing screen");
        LinkedHashMap<String,String> paths=new LinkedHashMap<String,String>();
        for(String id:ids) { String path=ScreenAssetSource.Paths.validate(ScreenJson.requireString(entries.get(id))); Map<String,Object> raw=read(source,rootDir+"/"+path); ScreenLayoutSpec spec=new ScreenLayoutSpec(raw); if(!id.equals(spec.screenId)) throw new IllegalArgumentException("screenId mismatch"); paths.put(id,path); }
        return new ScreenLayoutCatalog(rootDir,paths);
    }
    public ScreenLayoutSpec loadMerged(ScreenAssetSource source,String screenId,List<String> overrideAssetPaths) throws IOException {
        if(!screens.containsKey(screenId)) throw new IllegalArgumentException("unknown screenId");
        Map<String,Object> merged=read(source,rootDir+"/"+screens.get(screenId));
        if(overrideAssetPaths==null) throw new IllegalArgumentException("override paths");
        for(String path:overrideAssetPaths) {
            Map<String,Object> overlay=read(source,ScreenAssetSource.Paths.validate(path)); ScreenLayoutSpec.validateShape(overlay);
            if(ScreenJson.requireInt(overlay.get("schemaVersion"))!=1) throw new IllegalArgumentException("schemaVersion");
            if(overlay.containsKey("screenId") && !screenId.equals(ScreenJson.requireString(overlay.get("screenId")))) throw new IllegalArgumentException("screenId mismatch");
            merged=ScreenJson.mergeKeyLevel(merged,overlay);
        }
        ScreenLayoutSpec result=new ScreenLayoutSpec(merged); if(!screenId.equals(result.screenId)) throw new IllegalArgumentException("screenId mismatch"); return result;
    }
    private static Map<String,Object> read(ScreenAssetSource source,String path) throws IOException {
        ScreenAssetSource.Paths.validate(path); if(!source.exists(path)) throw new IOException("missing asset: "+path); return ScreenJson.requireObject(ScreenJson.parse(source.readText(path)));
    }
}
