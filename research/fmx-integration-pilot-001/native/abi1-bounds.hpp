#pragma once
// ABI1 parameter ranges extracted from the exact pinned FMX metadata, not an instrument bank.
#include <array>
namespace flow07 {
struct Bound {float lo,hi,initial;bool step;};
inline constexpr std::array<Bound,30> Bounds={{
{-60.0f,6.0f,-6.0f,false},
{0.0f,3.0f,2.0f,true},
{0.0f,100.0f,80.0f,false},
{0.0f,3.0f,3.0f,true},
{-24.0f,24.0f,0.0f,true},
{-50.0f,50.0f,7.0f,false},
{0.0f,100.0f,60.0f,false},
{0.0f,100.0f,35.0f,false},
{0.0f,100.0f,5.0f,false},
{0.0f,500.0f,15.0f,false},
{40.0f,18000.0f,3200.0f,false},
{0.5f,12.0f,1.8f,false},
{-100.0f,100.0f,45.0f,false},
{1.0f,2000.0f,8.0f,false},
{1.0f,2000.0f,220.0f,false},
{0.0f,100.0f,75.0f,false},
{1.0f,5000.0f,280.0f,false},
{1.0f,2000.0f,12.0f,false},
{1.0f,2000.0f,350.0f,false},
{0.0f,100.0f,30.0f,false},
{1.0f,5000.0f,300.0f,false},
{0.0f,3.0f,0.0f,true},
{0.0f,2.0f,0.0f,true},
{0.1f,20.0f,2.5f,false},
{0.0f,100.0f,15.0f,false},
{20.0f,1000.0f,320.0f,false},
{0.0f,85.0f,35.0f,false},
{0.0f,100.0f,18.0f,false},
{0.0f,100.0f,55.0f,false},
{0.0f,100.0f,20.0f,false},
}};
}
