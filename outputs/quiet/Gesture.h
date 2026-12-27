#pragma once
struct Gesture {
    struct Pair {
        bool armed=false,held=false;
        bool step(bool valid,bool a,bool b){
            if(!valid){armed=held=false;return false;}
            if(!a&&!b){armed=true;held=false;}
            if(!armed||!a||!b)return false;
            armed=false;held=true;return true;
        }
    } pair[3];
    bool closed[2]{};
    // bits 0/1: trigger/grip, -1 denotes inactive.
    bool step(int left,int right,float l,float r){
        bool busy=false;
        for(auto& p:pair)busy|=p.held;
        bool fire=pair[0].step(left>=0,left&1,left&2);
        fire|=pair[1].step(right>=0,right&1,right&2);
        closed[0]=l>=(closed[0]?.55f:.75f);
        closed[1]=r>=(closed[1]?.55f:.75f);
        fire|=pair[2].step(l>=0&&r>=0,closed[0],closed[1]);
        return fire&&!busy;
    }
};
