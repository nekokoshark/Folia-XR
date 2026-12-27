
#pragma once
#include <algorithm>
#include <cmath>
#include <optional>
#include <vector>
#include <limits>
namespace folia::xrwall {
constexpr double pi=3.14159265358979323846, radius=2.12;
constexpr double pxWorld=radius*1.36/2560.;
struct V3{double x,y,z;};
inline V3 operator+(V3 a,V3 b){return {a.x+b.x,a.y+b.y,a.z+b.z};}
inline V3 operator-(V3 a,V3 b){return {a.x-b.x,a.y-b.y,a.z-b.z};}
inline V3 operator*(V3 a,double s){return {a.x*s,a.y*s,a.z*s};}
inline double dot(V3 a,V3 b){return a.x*b.x+a.y*b.y+a.z*b.z;}
struct Rect{double x,y,w,h;};
struct Card {
  int id; Rect source;
  V3 centre,right,up,normal;
  double width,height;
};
struct Hit {int id; double x,y,t;};
inline Card place(int id,Rect r,double yaw,double elevation,double size=1){
  V3 n{std::sin(yaw)*std::cos(elevation),std::sin(elevation),-std::cos(yaw)*std::cos(elevation)};
  V3 right{std::cos(yaw),0,std::sin(yaw)};
  V3 up{-std::sin(yaw)*std::sin(elevation),std::cos(elevation),std::cos(yaw)*std::sin(elevation)};
  return {id,r,n*radius,right,up,n,r.w*pxWorld*size,r.h*pxWorld*size};
}
inline V3 point(const Card& c,double u,double v){
  return c.centre+c.right*((u-.5)*c.width)+c.up*((.5-v)*c.height);
}
inline std::optional<Hit> hit(const Card& c,V3 origin,V3 direction){
  double denom=dot(direction,c.normal);
  if(denom<=1e-10)return {};
  double t=dot(c.centre-origin,c.normal)/denom;if(t<=0)return {};
  auto d=origin+direction*t-c.centre;
  double u=.5+dot(d,c.right)/c.width, v=.5-dot(d,c.up)/c.height;
  if(u<0||u>1||v<0||v>1)return {};
  return Hit{c.id,c.source.x+u*c.source.w,c.source.y+v*c.source.h,t};
}
inline std::optional<Hit> hitWall(const std::vector<Card>& cards,V3 eye,V3 ray){
  std::optional<Hit> best;
  for(auto& c:cards){auto h=hit(c,eye,ray);if(h&&(!best||h->t<best->t))best=h;}
  return best;
}
// Distribute actual content cards around the viewer at original world-scale.
// Navigation is a separately anchored Card, never duplicated by layout.
// The caller supplies card capture rectangles from independent atlas tiles.
inline std::vector<Card> placeRing(const std::vector<Rect>& captures,double elevation=0,double yaw=0){
  std::vector<Card> out;if(captures.empty())return out;
  double total=0;for(auto r:captures)total+=2*std::atan(r.w*pxWorld/(2*radius));
  // Centre each original-proportion card inside its angular allotment.
  // Use more independent captured card regions to fill sparse rings;
  // never stretch a card to consume unused angular space.
  double gap=std::max(0.,(2*pi-total)/captures.size());
  double at=yaw-pi;
  for(size_t i=0;i<captures.size();++i){
    auto r=captures[i];double w=2*std::atan(r.w*pxWorld/(2*radius));
    at+=gap*.5+w*.5;out.push_back(place(int(i),r,at,elevation));at+=w*.5+gap*.5;
  }
  return out;
}
}

#include <cstdint>
#include <stdexcept>
#include <map>
#include <set>

namespace folia::xrwall {
// A key identifies a source tile, not an instance. Change revision for any
// crop/content change; do not recycle key + revision across page switches.
struct Tile {
  int key;
  Rect crop;
  std::uint64_t revision;
};
struct Instance {
  Card plane;
  Tile tile;
  double yaw;
};
inline double halfWidth(Rect r) {
  if (!(r.w>0 && r.h>0 && r.x>=0 && r.y>=0 &&
        std::isfinite(r.x+r.w) && std::isfinite(r.y+r.h)))
    throw std::invalid_argument("invalid source crop");
  return std::atan(r.w*pxWorld/(2*radius));
}
// One page per ring. Return the next source index rather than wrapping
// excess cards onto occupied geometry. One nav plane outside the row.
struct Page {
  std::vector<Instance> items;
  size_t next;
};
inline Page layout(const std::vector<Tile>& tiles,size_t start,Tile nav,
                   double yaw=0,double gutterPx=2) {
  if(start>tiles.size() || !(gutterPx>=0) || !std::isfinite(yaw+gutterPx))
    throw std::invalid_argument("invalid layout");
  halfWidth(nav.crop);
  const double gap=gutterPx*pxWorld/radius;
  Page p{{},start};
  double span=0,maxHeight=0;
  std::set<int> keys{nav.key};
  for(size_t i=start;i<tiles.size();++i){
    const auto& t=tiles[i];
    double step=2*halfWidth(t.crop)+gap;
    if(step>2*pi || !keys.insert(t.key).second)
      throw std::invalid_argument("invalid step or duplicate key");
    if(span+step>2*pi) break;
    span+=step;
    maxHeight=std::max(maxHeight,t.crop.h);
    ++p.next;
  }
  const double navPitch=std::atan(maxHeight*pxWorld/(2*radius))+gap+
                        std::atan(nav.crop.h*pxWorld/(2*radius));
  if(navPitch>=pi/2) throw std::invalid_argument("row too tall");
  p.items.push_back({place(0,nav.crop,yaw,-navPitch),nav,yaw});
  if(!span) return p;
  // Repeat a prefix only when the full remaining page fits.
  size_t count=p.next-start;
  if(p.next==tiles.size()){
    while(count<4096){
      double step=2*halfWidth(tiles[start+count%(p.next-start)].crop)+gap;
      if(span+step>2*pi) break;
      span+=step;
      ++count;
    }
  }
  const double spacing=gap+(2*pi-span)/count;
  double a=yaw-halfWidth(tiles[start].crop);
  for(size_t i=0;i<count;++i){
    auto t=tiles[start+i%(p.next-start)];
    double h=halfWidth(t.crop);
    a+=h;
    p.items.push_back({place(int(i+1),t.crop,a,0),t,a});
    a+=h+spacing;
  }
  return p;
}

struct Frame {
  std::vector<Card> draw;
  std::vector<Tile> uploads;
  std::vector<int> release;
};
// Synchronous render-thread contract: upload into a separate texture per key.
// Only acknowledge a successful upload. Use hitWall(frame.draw,...) and
// page.items[hit.id].tile.key for the corresponding input target.
class Resident {
  std::map<int,std::uint64_t> ready;
public:
  void reset(){ready.clear();}
  void uploaded(Tile t){ready[t.key]=t.revision;}
  Frame plan(const Page& p,double heading,double halfFov,double preload,
             double eyeOffset=0) const {
    if(!(halfFov>0 && halfFov<=pi && preload>=0 && eyeOffset>=0 &&
         std::isfinite(heading+preload+eyeOffset)))
      throw std::invalid_argument("invalid view");
    Frame f;
    std::set<int> wanted,visibleKeys,scheduled;
    std::vector<Tile> pending;
    for(auto& i:p.items){
      double distance=std::abs(std::remainder(i.yaw-heading,2*pi));
      // Keep tilted navigation resident. Expand for translated/stereo eyes.
      double limit=halfFov+halfWidth(i.tile.crop)+
                   std::asin(std::min(1.,eyeOffset/radius));
      bool visible=!i.plane.id || distance<=limit;
      if(visible){f.draw.push_back(i.plane);visibleKeys.insert(i.tile.key);}
      if(visible || distance<=limit+preload) wanted.insert(i.tile.key);
    }
    for(auto& i:p.items){
      if(!wanted.count(i.tile.key) || !scheduled.insert(i.tile.key).second) continue;
      auto it=ready.find(i.tile.key);
      if(it==ready.end() || it->second!=i.tile.revision){
        (visibleKeys.count(i.tile.key)?f.uploads:pending).push_back(i.tile);
      }
    }
    f.uploads.insert(f.uploads.end(),pending.begin(),pending.end());
    for(auto& entry:ready)
      if(!wanted.count(entry.first)) f.release.push_back(entry.first);
    return f;
  }
  void released(int key){ready.erase(key);}
};
}
