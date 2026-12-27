#include "SpatialWall.h"
#include <iostream>
#include <cassert>
using namespace folia::xrwall;
int main(){
  Tile nav{-1,{0,0,1200,120},1};
  std::vector<Tile> t;
  for(int i=0;i<25;i++) t.push_back({i,{8,4,592,480},1});
  auto page=layout(t,0,nav);
  assert(page.next==20 && page.items.size()==21);
  auto tail=layout(t,page.next,nav);
  assert(tail.next==25 && tail.items.size()==21);
  assert(layout({},0,nav).items.size()==1);
  assert(layout({t[0]},0,nav).items.size()==21);
  Resident cache;
  auto first=cache.plan(page,0,.68,.32);
  assert(first.draw.size()==6 && first.uploads.size()==8);
  assert(cache.plan(page,0,.68,.32).uploads.size()==8);
  for(auto tile:first.uploads) cache.uploaded(tile);
  assert(cache.plan(page,0,.68,.32).uploads.empty());
  t[0].revision++;
  page=layout(t,0,nav);
  auto dirty=cache.plan(page,0,.68,.32);
  assert(dirty.uploads.size()==1 && dirty.uploads[0].key==0);
  cache.uploaded(dirty.uploads[0]);
  // CPU reference textures encode source + local texel coordinates.
  std::map<int,std::vector<int>> pixels;
  cache.reset();
  size_t peak=0;
  int rays=0;
  for(int deg=-180;deg<=180;deg++){
    double a=deg*pi/180;
    auto frame=cache.plan(page,a,.68,.32,.04);
    for(int k:frame.release){ pixels.erase(k); cache.released(k); }
    for(auto tile:frame.uploads){
      if(tile.key>=0){
        auto& data=pixels[tile.key];
        data.resize(592*480);
        for(int j=0;j<592*480;j++) data[j]=tile.key*1000000+j;
      }
      cache.uploaded(tile);
    }
    peak=std::max(peak,pixels.size());
    for(int j=-38;j<=38;j++){
      double b=a+j*pi/180;
      V3 ray{std::sin(b),0,-std::cos(b)};
      int idx=int(std::round(b*20/(2*pi)));
      double x=296+std::tan(b-idx*2*pi/20)*radius/pxWorld;
      auto h=hitWall(frame.draw,{0,0,0},ray);
      if(x<0 || x>=592){assert(!h);continue;}
      int key=(idx%20+20)%20;
      assert(h && page.items[h->id].tile.key==key);
      assert(std::abs(h->x-8-x)<1e-8 && std::abs(h->y-244)<1e-8);
      int offset=int(h->y-4)*592+int(h->x-8+1e-8);
      assert(pixels.at(key).at(offset)==key*1000000+240*592+int(x+1e-8));
      ++rays;
    }
  }
  assert(peak<20 && 20*592>=std::ceil(2*pi*radius/pxWorld));
  auto f=cache.plan(tail,0,.68,.32);
  assert(f.uploads.size()==5);
  auto n=hitWall(f.draw,{0,0,0},tail.items[0].plane.centre);
  assert(n && n->id==0);
  std::cout<<"RING_PASS rays="<<rays<<" columns=11840 peakCards="<<peak
           <<" nav=1 staticUploads=0 dirtyUploads=1\n";
}
