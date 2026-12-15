(function () {
    'use strict';
    var api = window.__vsProbe;
    if (api && api.version === 'probe-5') return;
    if (window.__vsTimer) { clearInterval(window.__vsTimer); window.__vsTimer = null; }
    var seq = 0, currentScene, state, retryAt = 0;
    function shotState(now) {
        var cc = state ? state.engine : engine();
        var scene = cc && cc.director.getScene();
        if (scene !== currentScene) {
            currentScene = scene;
            state = null;
            retryAt = 0;
        }
        if (state && (state.physics.isValid === false || state.aim.isValid === false)) state = null;
        if (!state && scene && now >= retryAt) {
            retryAt = now + 500;
            sample();
        }
        if (!state) return 'waiting-for-aim';
        if (state.physics.turnStart) return 'balls-moving';
        var manager = state.data;
        var server = manager && manager.serverData;
        var bxCfg = window.__bxCfg || {};
        if (bxCfg.myTurnOnly && server && server.playerUid != null) {
            var myId = manager && manager.gameInfo && manager.gameInfo.myUserId;
            if (myId != null && myId !== '' && String(server.playerUid) !== String(myId)) return 'waiting-for-aim';
        }
        var rules = typeof gamepb === 'undefined' ? null : gamepb;
        var phases = rules && rules.Billiards_GameProcessType;
        var stages = rules && rules.Billiards_GameState;
        if (server && stages && stages.GState_End != null && server.sate === stages.GState_End) return 'waiting-for-aim';
        var phaseKnown = !!(server && server.process != null && phases && phases.GPT_AIM != null);
        if (phaseKnown && server.process !== phases.GPT_AIM) return 'waiting-for-aim';
        var opacity = state.aim.aimLineOpacity;
        if (opacity && typeof opacity.opacity === 'number') return opacity.opacity > 0 ? 'aiming' : 'waiting-for-aim';
        return phaseKnown ? 'aiming' : 'waiting-for-aim';
    }
    function round(v) { return typeof v === 'number' && isFinite(v) ? Math.round(v * 1000) / 1000 : null; }
    function vector(v) { return v ? [round(v.x), round(v.y), round(v.z)] : null; }
    function engine() {
        if (window.cc && window.cc.director) return window.cc;
        var keys = Object.keys(window);
        for (var i = 0; i < keys.length; i++) {
            try { var v = window[keys[i]]; if (v && v.director && typeof v.director.getScene === 'function') return v; } catch (ignored) {}
        }
        return null;
    }
    function matrix(n) {
        var m = n.worldMatrix;
        return m ? [round(m.m00), round(m.m01), round(m.m04), round(m.m05), round(m.m12), round(m.m13)] : null;
    }
    function details(n, path) {
        var mat = matrix(n), comps = n.components || n._components || [], ui = null, slider = null, colliders = [];
        for (var i = 0; i < comps.length; i++) {
            var c = comps[i];
            if (c.contentSize && c.anchorPoint) ui = {size: [round(c.contentSize.width), round(c.contentSize.height)], anchor: [round(c.anchorPoint.x), round(c.anchorPoint.y)]};
            if (typeof c.progress === 'number') slider = round(c.progress);
            if (typeof c.radius === 'number') colliders.push({radius: round(c.radius), offset: vector(c.offset), enabled: c.enabled});
        }
        return {path: path, active: n.active, activeInHierarchy: n.activeInHierarchy,
            local: vector(n.position), world: vector(n.worldPosition), scale: vector(n.scale), matrix: mat,
            localAngle: round(n.angle), worldAngle: mat ? round(Math.atan2(mat[1], mat[0]) * 180 / Math.PI) : null,
            rotation: n.rotation ? [round(n.rotation.x), round(n.rotation.y), round(n.rotation.z), round(n.rotation.w)] : null,
            ui: ui, progress: slider, colliders: colliders};
    }
    function loadedModule(name) {
        var loader = window.System;
        return loader && typeof loader.get === 'function' && loader.get('chunks:///_virtual/' + name + '.ts');
    }
    function nativeTable(physics, container, slider, aim, data) {
        if (!physics || !container || !slider || !aim || !aim.dir) return null;
        var table = container.worldMatrix;
        if (!table) return null;
        var scale = Math.hypot(table.m00, table.m01);
        if (!(scale > 0) || !Number.isFinite(slider.maxPower) || slider.maxPower <= 0) return null;
        var selfId = data && data.gameInfo && data.gameInfo.myUserId;
        var server = data && data.serverData;
        var players = server && server.gamePlayers;
        var player = selfId != null && selfId !== '' && Array.isArray(players) && players.find(function (p) {
            return p.base && String(p.base.uid) === String(selfId);
        });
        function point(v) {
            return {x: table.m00*v.x + table.m04*v.y + table.m12, y: table.m01*v.x + table.m05*v.y + table.m13};
        }
        function boundary(shape) {
            return {minX:shape.greaterThanX || null,maxX:shape.smallerThanX || null,
                minY:shape.greaterThanY || null,maxY:shape.smallerThanY || null};
        }
        return {maxPower:slider.maxPower, scale:scale, timeStep:physics.physicsTimeStep,
            drag:physics.drag, dragScale:physics.dragScale, dragAcc:physics.dragAcc,
            group:player ? Number(player.ballType) : 0,
            aimVisible:aim.aimLineOpacity && typeof aim.aimLineOpacity.opacity === 'number' ? aim.aimLineOpacity.opacity > 0 : null,
            turnKnown:selfId != null && selfId !== '' && server && server.playerUid != null,
            myTurn:server && String(server.playerUid) === String(selfId), moving:!!physics.turnStart,
            direction:{x:table.m00*aim.dir.x+table.m04*aim.dir.y,y:table.m01*aim.dir.x+table.m05*aim.dir.y},
            inverse:{a:table.m00,b:table.m01,c:table.m04,d:table.m05,x:table.m12,y:table.m13},
            balls:physics.circles.flatMap(function (ball, index) {
                if (!ball.available) return [];
                // The native simulation always reserves index zero for the cue ball.
                var id = index === 0 ? 0 : Number(ball.id);
                var p = point(ball.position);
                return [{id:id,x:p.x,y:p.y,r:ball.radius*scale}];
            }),
            rails:physics.lines.map(function (r) {
                return {a:point(r.start),b:point(r.end),normal:{x:table.m00*r.normal.x+table.m04*r.normal.y,
                    y:table.m01*r.normal.x+table.m05*r.normal.y},bounds:boundary(r)};
            }),
            pockets:physics.holes.map(function (h) {
                var p=point(h.position); p.r=h.radius*scale; p.bounds=boundary(h); return p;
            })};
    }
    function sample() {
        var out = {version: 'probe-5', seq: ++seq, time: Date.now(), balls: [], aim: [], power: [], geometry: []};
        try {
            var cc = engine(), scene = cc && cc.director.getScene();
            if (!scene) { out.status = cc ? 'no-scene' : 'no-engine'; return out; }
            out.scene = scene.name;
            var count = 0, physics, container, slider, aim;
            function component(n, predicate) { return (n.components || n._components || []).find(predicate); }
            function walk(n, path, depth) {
                if (!n || depth > 40 || ++count > 6000) return;
                var name = n.name || '', full = path + '/' + name;
                if (name === 'Physics' && n.activeInHierarchy) physics = component(n, function (c) {
                    return typeof c.hitCueBall === 'function' && Array.isArray(c.circles) && Array.isArray(c.holes) && Array.isArray(c.lines);
                }) || physics;
                if (/\/Physics\/container$/.test(full) && n.activeInHierarchy) container = n;
                if (name === 'PowerSlider' && n.activeInHierarchy) slider = component(n, function (c) {
                    return typeof c.maxPower === 'number' && typeof c.adjustMaxPower === 'function';
                }) || slider;
                if (!aim && n.activeInHierarchy) aim = component(n, function (c) {
                    return typeof c.adjustPower === 'function' && c.dir;
                }) || aim;
                if (/^BilliardsBall(?:-\d+)?$/.test(name)) out.balls.push(details(n, full));
                if (/\/(?:touchPanel)(?:\/|$)/.test(full) && /^(Line|Circle|Cue|CueBall|Others90|touchPanel)$/.test(name)) out.aim.push(details(n, full));
                if (/\/PowerSlider(?:\/|$)/.test(full)) out.power.push(details(n, full));
                if (/\/(?:Physics|container)(?:\/|$)/.test(full) && /^(Physics|container|desk|Top|Bottom|LeftTop|LeftBottom|RightTop|RightBottom|h[1-6]|.*Hole.*)$/.test(name)) out.geometry.push(details(n, full));
                var children = n.children || [];
                for (var i = 0; i < children.length; i++) walk(children[i], full, depth + 1);
            }
            walk(scene, '', 0);
            out.nodes = count;
            if (!aim && slider && slider.aim && slider.aim.dir) aim = slider.aim;
            var physicsModule = !physics && loadedModule('Physics');
            if (physicsModule && physicsModule.Physics) physics = physicsModule.Physics.inst;
            var module = loadedModule('DataManager');
            var data = module && module.DataManager && module.DataManager.inst;
            if (physics && aim) state = {engine:cc, physics:physics, aim:aim, data:data};
            out.table = nativeTable(physics, container, slider, aim, data);
            out.status = out.balls.length ? 'balls-present' : 'waiting-for-game';
        } catch (e) { out.status = 'error'; out.error = String(e); }
        window.__vsState = out;
        return out;
    }
    window.__vsProbe = {version: 'probe-5', sample: sample, shotState:shotState};
}());
