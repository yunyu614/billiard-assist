(function () {
    'use strict';
    if(window.__vsAimOverlay) return;
    var canvas=document.createElement('canvas');
    canvas.id='vsoul-billiards-trajectory';
    canvas.style.cssText='position:fixed;left:0;top:0;width:100%;height:100%;pointer-events:none;z-index:2147483647;';
    canvas.style.visibility='hidden';
    document.documentElement.appendChild(canvas);
    var ctx=canvas.getContext('2d'), stopped=false,last=0, previousBalls={},stableFrames=0, previousShot, segments=[];
    // Leave a small speed margin for differences between the predictor and the live game.
    var powerMargin=0.97;
    var stats={version:'aim-6-ready',status:'waiting',segments:0,model:'dynamic-no-spin'};
    window.__vsAimOverlay={stats:stats,stop:function(){stopped=true;canvas.style.display='none';}};
    function xy(n) { return {x:n.world[0],y:n.world[1]}; }
    function ending(n) { return n.path.substring(n.path.lastIndexOf('/')+1); }
    function size(n) {return n.ui&&n.ui.size;}
    function engine() {
        var keys=Object.keys(window);
        for(var i=0;i<keys.length;i++){try{var e=window[keys[i]];if(e&&e.director&&e.view&&e.view.getVisibleSize)return e;}catch(ignored){}}
        return null;
    }
    function render() {
        var width=window.innerWidth,height=window.innerHeight,dpr=window.devicePixelRatio||1;
        if(canvas.width!==Math.round(width*dpr)||canvas.height!==Math.round(height*dpr)){canvas.width=Math.round(width*dpr);canvas.height=Math.round(height*dpr);}
        ctx.setTransform(dpr,0,0,dpr,0,0);ctx.clearRect(0,0,width,height);
        stats.segments=0;stats.pots=0;stats.scratches=0;stats.opponentPots=0;
        var f=window.__vsProbe.sample(),math=window.__vsBilliardsMath;
        if(f.status!=='balls-present'){stats.status=f.status;return;}
        var pivot=f.aim.filter(function(n){return /\/touchPanel\/Line$/.test(n.path)&&n.activeInHierarchy;})[0];
        var aim=f.aim.filter(function(n){return /\/touchPanel\/Line\/Circle$/.test(n.path)&&n.activeInHierarchy;})[0];
        var native=f.table, power=null;
        if(!pivot||(!aim&&!native)||native&&native.aimVisible===false){
            stableFrames=0;stats.status='no-aim';return;
        }
        var geo=f.geometry.filter(function(n){return n.activeInHierarchy&&n.world&&n.matrix;});
        var pockets=geo.filter(function(n){return /^h[1-6]$/.test(ending(n));}).map(function(n){var p=xy(n);p.r=20*Math.hypot(n.matrix[0],n.matrix[1]);return p;});
        if(pockets.length!==6){stats.status='missing-pockets';return;}
        var left=Math.min.apply(null,pockets.map(function(p){return p.x;})),right=Math.max.apply(null,pockets.map(function(p){return p.x;})),bottom=Math.min.apply(null,pockets.map(function(p){return p.y;})),top=Math.max.apply(null,pockets.map(function(p){return p.y;}));
        var container=geo.filter(function(n){return /\/Physics\/container$/.test(n.path);})[0];
        if(!container){stats.status='missing-container';return;}
        var physicalScale=Math.hypot(container.matrix[0],container.matrix[1]);
        var balls=f.balls.filter(function(n){return n.activeInHierarchy&&n.world&&n.world[0]>=left&&n.world[0]<=right&&n.world[1]>=bottom&&n.world[1]<=top;}).map(function(n){var p=xy(n),r=n.colliders[0]&&n.colliders[0].radius;p.id=n.path;p.r=(r||20)*physicalScale;return p;});
        if(native&&native.moving){stableFrames=0;stats.status='balls-moving';return;}
        if(native&&native.balls.some(function(b){return b.id===0;})&&native.rails.length>=6
                &&native.balls.every(function(b){return Number.isInteger(b.id)&&b.id>=0&&b.id<=15&&b.r>0;})
                &&new Set(native.balls.map(function(b){return b.id;})).size===native.balls.length
                &&native.pockets.length===6&&native.timeStep>=0.005&&native.timeStep<=0.05
                &&native.drag>0&&native.dragAcc>0&&native.dragScale>0&&native.dragScale<1){
            power={maxPower:native.maxPower*native.scale*powerMargin,scale:native.scale,timeStep:native.timeStep,
                drag:native.drag*native.scale,dragAcc:native.dragAcc*native.scale,dragScale:native.dragScale,
                inverse:native.inverse};
            var blackAllowed=(native.group===1||native.group===2)&&!native.balls.some(function(b){
                return b.id!==8&&math.ballSide(b.id,native.group,false)==='own';
            });
            balls=native.balls.map(function(b){return Object.assign({},b,{side:math.ballSide(b.id,native.group,blackAllowed)});});
            pockets=native.pockets;
        }
        stats.physics=power?'native-parameters':'default-parameters';
        var moving=Object.keys(previousBalls).length!==balls.length,nextBalls={};
        balls.forEach(function(b){var old=previousBalls[b.id];if(!old||Math.hypot(old.x-b.x,old.y-b.y)>0.5)moving=true;nextBalls[b.id]={x:b.x,y:b.y};});
        previousBalls=nextBalls;stableFrames=moving?0:stableFrames+1;
        if(stableFrames<3){stats.status='balls-moving';return;}
        var origin=xy(pivot),nearest=null,distance=Infinity;
        balls.forEach(function(b){var dist=Math.hypot(b.x-origin.x,b.y-origin.y);if(dist<distance){nearest=b;distance=dist;}});
        if(!nearest||distance>Math.min(3,nearest.r*0.2)){stats.status='cue-not-aligned';stats.cueError=distance;return;}
        if(power&&nearest.id!==0){stats.status='cue-not-aligned';return;}
        if(!power&&!aim){stats.status='no-aim';return;}
        var direction=math.unit(power?native.direction:{x:aim.world[0]-origin.x,y:aim.world[1]-origin.y});
        if(!direction){stats.status='no-direction';return;}
        var rails=geo.filter(function(n){return /^(Top|Bottom|RightTop|RightBottom|LeftTop|LeftBottom|[LR].*Hole.*)$/.test(ending(n))&&size(n);}).map(function(n){
            var m=n.matrix,w=n.ui.size[0],a=n.ui.anchor[0],y=(0.5-n.ui.anchor[1])*n.ui.size[1];
            function transform(x){return {x:m[0]*x+m[2]*y+m[4],y:m[1]*x+m[3]*y+m[5]};}
            return {a:transform(-a*w),b:transform((1-a)*w),thickness:n.ui.size[1]*Math.hypot(m[2],m[3])/2};
        });
        if(power)rails=native.rails;
        if(rails.length<6){stats.status='missing-rails';return;}
        var cc=engine(),visible=cc&&cc.view.getVisibleSize(),gameCanvas=document.querySelector('#GameCanvas')||Array.prototype.filter.call(document.querySelectorAll('canvas'),function(c){return c!==canvas;})[0];
        if(!visible||!gameCanvas){stats.status='missing-viewport';return;}
        var rect=gameCanvas.getBoundingClientRect(),visibleOrigin=cc.view.getVisibleOrigin?cc.view.getVisibleOrigin():{x:0,y:0};
        function screen(p){return {x:rect.left+(p.x-visibleOrigin.x)/visible.width*rect.width,y:rect.bottom-(p.y-visibleOrigin.y)/visible.height*rect.height};}
        // The captured build uses the slider strength as local units per second.
        // Without a compatible runtime snapshot use the shipped defaults and omit pocket claims.
        var bxCfg=window.__bxCfg||{};
        var physics=power||{maxPower:2200*physicalScale*powerMargin,scale:physicalScale,timeStep:1/60,
            drag:5*physicalScale,dragAcc:(5/60/1.35)*physicalScale,dragScale:0.979};
        var shot={origin:{x:nearest.x,y:nearest.y},direction:direction,cueId:nearest.id,
            balls:balls,rails:rails,pockets:pockets,physics:physics};
        var shotKey=JSON.stringify(shot);
        if(shotKey!==previousShot){
            segments=math.predict(shot);
            if(bxCfg.showBounce===false)segments=segments.filter(function(s){return s.event!=='rail';});
            previousShot=shotKey;
        }
        // Draw ordinary branches first so a pocket route stays visible above them.
        function priority(s){if(!power)return 0;return s.scratchPath||s.opponentPath ? 2 : s.potPath||s.neutralPath ? 1 : 0;}
        segments.slice().sort(function(a,b){return priority(a)-priority(b);}).forEach(function(s){
            var a=screen(s.from),b=screen(s.to),highlight=priority(s)>0;
            var color=priority(s)===2?'#ff5263':power&&s.potPath?'#69ff48':s.kind==='cue'?'#63f5ff':'#ffd45a';
            ctx.strokeStyle=color;ctx.globalAlpha=highlight?1:Math.max(0.25,Math.min(0.95,s.energy));ctx.lineWidth=highlight?4:(bxCfg.lineWidth||2);
            ctx.shadowColor=color;ctx.shadowBlur=highlight?8:0;ctx.setLineDash(highlight||s.kind==='cue'?[]:[7,4]);
            ctx.beginPath();ctx.moveTo(a.x,a.y);ctx.lineTo(b.x,b.y);ctx.stroke();ctx.setLineDash([]);
            if(s.event!=='end'){ctx.beginPath();ctx.arc(b.x,b.y,highlight?4:3,0,Math.PI*2);ctx.stroke();}
            if(power&&bxCfg.showPot!==false&&s.event==='pocket'){
                var pocket=screen(s.pocket),scratch=s.ball===nearest.id;
                var opponent=s.side==='opponent';
                if(scratch)stats.scratches++;else if(opponent)stats.opponentPots++;else stats.pots++;
                ctx.strokeStyle=scratch||opponent?'#ff5263':s.side==='own'?'#69ff48':'#ffd45a';ctx.lineWidth=3;ctx.globalAlpha=1;
                ctx.beginPath();ctx.arc(pocket.x,pocket.y,13,0,Math.PI*2);ctx.stroke();
                ctx.shadowBlur=0;ctx.fillStyle=ctx.strokeStyle;ctx.font='bold 12px sans-serif';ctx.textAlign='center';ctx.fillText(scratch?'预测母球落袋':opponent?'预测对方球落袋':'预测落袋',pocket.x,pocket.y-18);
            }
            ctx.shadowBlur=0;
        });
        ctx.globalAlpha=1;stats.status='drawn';stats.segments=segments.length;stats.cueError=distance;stats.balls=balls.length;stats.rails=rails.length;stats.viewport=[visible.width,visible.height,rect.width,rect.height];
    }
    function tick(time) {
        if (stopped) return;
        if (time-last>50) {
            last=time;
            try {
                var probe=window.__vsProbe;
                var state=probe.shotState ? probe.shotState(time) : 'aiming';
                if (state==='aiming') {
                    render();
                } else {
                    stableFrames=0;
                    stats.status=state;
                    stats.segments=stats.pots=stats.scratches=stats.opponentPots=0;
                }
            } catch (e) {
                stats.status='error';
                stats.error=String(e);
            }
            var visibility=stats.status==='drawn' ? 'visible' : 'hidden';
            if (canvas.style.visibility!==visibility) canvas.style.visibility=visibility;
        }
        window.requestAnimationFrame(tick);
    }
    window.requestAnimationFrame(tick);
}());
