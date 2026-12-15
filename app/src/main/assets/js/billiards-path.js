(function (host) {
    'use strict';
    var EPS = 0.0001;
    function add(a,b) { return {x:a.x+b.x,y:a.y+b.y}; }
    function sub(a,b) { return {x:a.x-b.x,y:a.y-b.y}; }
    function mul(a,k) { return {x:a.x*k,y:a.y*k}; }
    function dot(a,b) { return a.x*b.x+a.y*b.y; }
    function length(a) { return Math.sqrt(dot(a,a)); }
    function unit(a) { var size=length(a); return size>EPS?mul(a,1/size):null; }
    function circle(origin,direction,center,radius) {
        var rel=sub(origin,center), b=dot(rel,direction), c=dot(rel,rel)-radius*radius, disc=b*b-c;
        if (disc<0) return null;
        var t=-b-Math.sqrt(disc);
        if (t<=EPS) return c<=EPS && b < -EPS ? {t:0,normal:unit(rel)} : null;
        return {t:t,normal:unit(sub(add(origin,mul(direction,t)),center))};
    }
    // Sweep a circle against a finite rail, including its rounded endpoints.
    function capsule(origin,direction,a,b,radius) {
        var axis=unit(sub(b,a)); if(!axis) return circle(origin,direction,a,radius);
        var normal={x:-axis.y,y:axis.x}, distance=dot(sub(origin,a),normal), speed=dot(direction,normal), extent=length(sub(b,a)), best=null;
        if(Math.abs(speed)>EPS) {
            for(var sign=-1;sign<=1;sign+=2) {
                var t=(sign*radius-distance)/speed;
                if(t<=EPS) continue;
                var p=add(origin,mul(direction,t)), along=dot(sub(p,a),axis), n=mul(normal,sign);
                if(along>=0&&along<=extent&&dot(direction,n)<0) {
                    if(!best||t<best.t) best={t:t,normal:n};
                }
            }
        }
        [a,b].forEach(function(p){var hit=circle(origin,direction,p,radius);if(hit&&(!best||hit.t<best.t))best=hit;});
        return best;
    }
    // Event-driven simulation: all balls advance by the same delta time.
    // Coordinates and velocities are private copies; no Cocos state is changed.
    function predict(state) {
        var physics=state.physics, maxSpeed=physics?physics.maxPower:1;
        var horizon=physics?15:state.distance||2500, result=[], elapsed=0, events=0;
        var nextTick=0, tickEnd=horizon;
        var tickTolerance=1e-9;
        function insideBounds(point,bounds) {
            if(!bounds||!physics)return true;
            var m=physics.inverse,dx=point.x-m.x,dy=point.y-m.y,det=m.a*m.d-m.b*m.c;
            var x=(m.d*dx-m.c*dy)/det,y=(m.a*dy-m.b*dx)/det;
            return (bounds.minX==null||x>=bounds.minX)&&(bounds.maxX==null||x<=bounds.maxX)
                &&(bounds.minY==null||y>=bounds.minY)&&(bounds.maxY==null||y<=bounds.maxY);
        }
        var balls=state.balls.map(function(b){return {id:b.id,x:b.id===state.cueId?state.origin.x:b.x,y:b.id===state.cueId?state.origin.y:b.y,r:b.r,side:b.side,v:{x:0,y:0},active:true,start:null,parents:[],last:-1};});
        var cue=balls.filter(function(b){return b.id===state.cueId;})[0], direction=unit(state.direction);
        if(!cue||!direction)return result;
        cue.v=mul(direction,maxSpeed);cue.start={x:cue.x,y:cue.y};
        function speed2(b){return dot(b.v,b.v);}
        function emit(b,event,pocket){
            if(!b.start)return -1;
            var index=result.length;
            result.push({from:b.start,to:{x:b.x,y:b.y},ball:b.id,kind:b.id===state.cueId?'cue':'target',event:event,side:b.side,energy:speed2(b)/(maxSpeed*maxSpeed),parent:b.last,parents:b.parents.slice(),pocket:pocket||null,time:elapsed});
            b.last=index;b.start=null;return index;
        }
        function begin(b,parents){b.parents=parents.filter(function(index,pos,list){return index>=0&&list.indexOf(index)===pos;});if(speed2(b)>0.000001)b.start={x:b.x,y:b.y};}
        while(elapsed<horizon-EPS&&events<100&&result.length<180){
            if(physics&&elapsed>=nextTick-tickTolerance){
                nextTick+=physics.timeStep;
                tickEnd=Math.min(nextTick,horizon);
                balls.forEach(function(b){
                    if(!b.active||!b.start)return;
                    var speed=length(b.v);
                    var components = b.v;
                    if (physics.inverse) {
                        var m = physics.inverse;
                        var det = m.a*m.d - m.b*m.c;
                        components = {
                            x:(m.d*b.v.x - m.c*b.v.y) / det * physics.scale,
                            y:(m.a*b.v.y - m.b*b.v.x) / det * physics.scale
                        };
                    }
                    if (Math.abs(components.x)+Math.abs(components.y) < physics.scale) {
                        emit(b,'end');
                        b.v={x:0,y:0};
                        return;
                    }
                    var factor=speed>physics.drag?physics.dragScale:Math.max(0,1-physics.dragAcc/speed);
                    b.v=mul(b.v,factor);
                    if(factor===0)emit(b,'end');
                });
            }
            var best={t:tickEnd-elapsed,type:'end'},moving=false;
            function earlier(time) {
                return time < best.t || best.type === 'end' && time <= best.t + tickTolerance;
            }
            balls.forEach(function(b,index){
                if(!b.active||speed2(b)<0.000001)return;
                moving=true;var speed=length(b.v),d=mul(b.v,1/speed);
                (state.rails||[]).forEach(function(rail){var hit=capsule(b,d,rail.a,rail.b,b.r+(rail.thickness||0));if(hit&&earlier(hit.t/speed)&&insideBounds(add(b,mul(d,hit.t)),rail.bounds)){
                    var normal=rail.normal?unit(rail.normal):hit.normal;
                    if(normal&&dot(d,normal)<-EPS)best={t:hit.t/speed,type:'rail',ball:b,normal:normal};
                }});
                (state.pockets||[]).forEach(function(p){var hit=circle(b,d,p,p.r);if(hit&&earlier(hit.t/speed)&&insideBounds(add(b,mul(d,hit.t)),p.bounds))best={t:hit.t/speed,type:'pocket',ball:b,pocket:p};});
            });
            for(var i=0;i<balls.length;i++)for(var j=i+1;j<balls.length;j++){
                var a=balls[i],b=balls[j];if(!a.active||!b.active)continue;
                var relative=sub(a.v,b.v),relativeSpeed=length(relative);if(relativeSpeed<EPS)continue;
                var hit=circle(a,mul(relative,1/relativeSpeed),b,a.r+b.r);
                if(hit&&earlier(hit.t/relativeSpeed))best={t:hit.t/relativeSpeed,type:'ball',ball:a,other:b};
            }
            if(!moving)break;
            balls.forEach(function(b){if(b.active){b.x+=b.v.x*best.t;b.y+=b.v.y*best.t;}});elapsed+=best.t;
            if(best.type==='end'){if(physics)continue;break;}
            events++;
            var a=best.ball;
            if(best.type==='pocket'){emit(a,'pocket',best.pocket);a.active=false;a.v={x:0,y:0};}
            else if(best.type==='rail'){
                var segment=emit(a,'rail');
                a.v=mul(sub(a.v,mul(best.normal,2*dot(a.v,best.normal))),physics?1:Math.sqrt(0.8));
                begin(a,[segment]);
            }else{
                var b=best.other,normal=unit(sub(b,a));if(!normal)break;
                var closing=dot(sub(a.v,b.v),normal);if(closing<=EPS)break;
                var ownA=emit(a,'ball'),ownB=emit(b,'ball');
                var dependencies=[ownA>=0?ownA:a.last,ownB>=0?ownB:b.last];
                a.v=sub(a.v,mul(normal,closing));b.v=add(b.v,mul(normal,closing));
                begin(a,dependencies);begin(b,dependencies);
            }
        }
        balls.forEach(function(b){if(b.active)emit(b,'end');});
        result.forEach(function(s,index){
            if(s.event!=='pocket')return;
            var flag=s.ball===state.cueId?'scratchPath':s.side==='opponent'?'opponentPath':s.side==='own'||s.side==null?'potPath':'neutralPath',pending=[index],seen={};
            while(pending.length){var current=pending.pop();if(current<0||seen[current])continue;seen[current]=true;result[current][flag]=true;(result[current].parents||[]).forEach(function(parent){pending.push(parent);});}
        });
        return result;
    }
    function ballSide(id,group,blackAllowed) {
        if(id===0)return 'cue';
        if(id===8)return blackAllowed?'own':'neutral';
        if(!Number.isInteger(id)||id<1||id>15||(group!==1&&group!==2))return 'neutral';
        return (id<8?1:2)===group?'own':'opponent';
    }
    host.__vsBilliardsMath={ballSide:ballSide,predict:predict,circle:circle,capsule:capsule,unit:unit};
}(typeof window==='undefined'?globalThis:window));
