#pragma once
#include "SpatialWall.h"
namespace folia::xrwall {
// A vertical navigation seam is centered on the original heading, not placed
// underneath the wall. Every plane retains its own original texel pitch.
inline Page seamLayout(const std::vector<Tile>& cards,Tile nav){
    constexpr double gap=10.*pxWorld/radius;
    struct Column{std::vector<Tile> members;double width,height;};
    std::vector<Column> columns;
    auto add=[&](const Tile& t,bool stack){
        auto w=t.crop.w,h=t.crop.h;
        if(stack&&!columns.empty()){
            auto& c=columns.back();
            if(c.members.front().key>0 && std::abs(c.width-w)<.15*w &&
               c.height+h+10<=1550){
                c.members.push_back(t);c.height+=h+10;c.width=std::max(c.width,w);return;
            }
        }
        columns.push_back({{t},w,h});
    };
    add(nav,false);
    for(auto& t:cards)if(t.key<0)add(t,false);
    const size_t fixed=columns.size();
    for(auto& t:cards)if(t.key>0)add(t,true);
    auto extent=[](const Column& c){return 2*std::atan(.5*c.width*pxWorld/radius);};
    double span=0;
    for(auto& c:columns)span+=extent(c)+gap;
    if(span>2*pi)throw std::invalid_argument("full page not placeable");
    const auto available=columns.size()-fixed;
    size_t idx=0;
    while(available&&columns.size()<512){
        auto c=columns[fixed+(idx++%available)];
        double step=extent(c)+gap;
        if(span+step>2*pi)break;
        span+=step;columns.push_back(c);
    }
    const double pad=gap+(available?(2*pi-span)/columns.size():0.);
    double yaw=-extent(columns.front())*.5;
    Page result{{},cards.size()};
    for(auto& c:columns){
        double width=extent(c);
        yaw+=width*.5;
        double top=c.height*.5;
        for(auto& t:c.members){
            auto plane=place(int(result.items.size()),t.crop,yaw,0);
            plane.centre.y=(top-t.crop.h*.5)*pxWorld;
            result.items.push_back({plane,t,yaw});
            top-=t.crop.h+10;
        }
        yaw+=width*.5+pad;
    }
    return result;
}
}
