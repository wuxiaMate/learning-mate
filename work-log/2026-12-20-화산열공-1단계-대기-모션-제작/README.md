# 화산열공 1단계 대기 모션 제작

[1단계 투명 원본](<file:///C:/Users/Unpack/Desktop/화산파 캐릭터/화산열공 1단계 캐릭터-투명.png>)으로 호흡과 눈 깜빡임이 포함된 4초 길이의 반복 동작을 만들었다. 1단계만 작업했다.

## 추가한 파일

| 결과물 | 배경 | 크기 |
| --- | --- | ---: |
| [hwasan_stage1_idle_00001.mp4](file:///C:/ssafy/hwasanImage/video/hwasan_stage1_idle_00001.mp4) | 아이보리 #F8F4EB | 310,167바이트 |
| [hwasan_stage1_idle_00001.gif](file:///C:/ssafy/hwasanImage/video/hwasan_stage1_idle_00001.gif) | 투명 | 8,246,683바이트 |

두 파일은 768×768, 25fps, 100프레임이다. 이번 비교에서는 MP4가 GIF의 약 3.8% 크기다. MP4는 재생기에서 반복을 켜야 하며 GIF에는 무한 반복이 설정되어 있다. 원본과 앱 코드, 기존 ComfyUI 설정 및 워크플로는 유지했다.

## 작업 흐름

1. 원본의 자세와 목검 형태를 유지하기 위해 1단계 이미지 좌표에 맞춰 메모리에서 동작을 계산했다. 가슴과 어깨가 먼저 올라가고 머리와 손목이 시차를 두고 따라온다. 목검을 쥔 손과 발이 같이 움직이지 않도록 동작 범위를 분리했다.
2. 약 2.4초에 양쪽 눈꺼풀이 눈동자를 덮었다가 열리도록 했다. 한 주기에서 끝점은 다음 주기의 시작과 같으므로 끝점을 중복 저장하지 않았다.
3. ComfyUI의 Video Helper Suite로 투명 프레임을 불러왔다. ImageCompositeMasked로 배경을 합성하고 VHS_VideoCombine으로 H.264, yuv420p, CRF 15 영상 파일을 만들었다. Wan 모델로 캐릭터를 다시 생성하지 않았다.
4. 같은 투명 프레임에서 FFmpeg로 GIF 팔레트를 구성했다. 배경 투명도를 살리고 25fps, 무한 반복으로 인코딩했다.

## 검증 결과

- FFmpeg로 두 파일을 끝까지 디코딩해 각 100프레임, 4.00초를 확인했다. 시작, 들숨, 눈 감기, 마지막 프레임과 눈 깜빡임 전후 8개 프레임을 비교했다.
- 인코딩 전 100개 프레임에서 발이 있는 하단 148픽셀의 해시가 모두 일치했다. 별도로 계산한 4초 시점의 프레임은 0초 프레임과 바이트 단위로 일치했다.
- GIF의 반복 값은 0이며, 100프레임 모두 왼쪽 위 16×16 영역의 알파 최댓값은 0이었다. 대표 프레임의 얼굴은 불투명했다.

## 투명 WebM 및 애니메이션 WebP 추가

원본 PNG 100프레임을 FFmpeg로 각각 인코딩했다. [화질 비교 이미지](화질-비교.png)는 각 파일에서 같은 프레임(1.68초)을 디코딩해 아이보리 배경에 놓고 얼굴을 2배로 확대했다.

| 형식 | 크기 | 투명 배경 | 캐릭터 PSNR | 반투명 경계 PSNR |
| --- | ---: | --- | ---: | ---: |
| MP4 | 310,167바이트 | 아이보리 고정 | 38.64 dB | 34.51 dB |
| [WebM](file:///C:/ssafy/hwasanImage/video/hwasan_stage1_idle_00001.webm) | 433,270바이트 | 지원 | 38.85 dB | 36.76 dB |
| [WebP](file:///C:/ssafy/hwasanImage/video/hwasan_stage1_idle_00001.webp) | 3,855,556바이트 | 지원 | 39.07 dB | 43.20 dB |
| GIF | 8,246,683바이트 | 이진 투명도 | 26.93 dB | 13.93 dB |

- WebM은 VP9, yuva420p, CRF 18을 사용했다. WebP는 libwebp_anim의 품질 93, 압축 단계 4로 인코딩했다. 기존 MP4와 GIF는 유지했다.
- 디코딩 결과 두 파일 모두 768×768, 25fps, 100프레임, 4초였다. WebP의 프레임별 지연은 40ms이고 반복 값은 0(무한)이다. WebM은 재생기에서 반복 재생을 설정한다.
- WebM은 libvpx-vp9 디코더를 사용했다. 두 파일 모두 모든 프레임에서 모서리 두 곳은 투명하고 얼굴 안쪽은 불투명한 것을 확인했다. WebP의 알파값은 58,982,400개 픽셀 모두 원본과 일치했다. WebM의 반투명 경계에서 알파값 평균 절대 오차는 255점 기준 2.34였다.
- PSNR은 원본과 결과를 같은 아이보리 배경에 합성해 100프레임의 RGB 오차로 계산했다. 캐릭터는 원본 알파가 0보다 큰 영역, 반투명 경계는 1~254인 영역이다. 수치가 높을수록 해당 영역이 원본과 가깝다. 이 수치는 이번 인코딩 설정에만 해당한다.
- 투명 영상 재생을 지원하는 환경에서는 WebM이 WebP보다 약 89% 작다. 원본의 반투명 경계를 유지하는 데에는 WebP가 유리하다. 실제 앱 기기에서의 재생은 별도 확인이 필요하다.

<details>
<summary>1단계 전용 프레임 생성 코드와 인코딩 설정</summary>

아래 코드는 작업 중 PowerShell 세션에서 실행한 내용이다. 소스 파일로 설치하지 않았다. 좌표는 1단계의 2048×2048 원본 기준이다.

```powershell
$src='C:\Users\Unpack\Desktop\화산파 캐릭터\화산열공 1단계 캐릭터-투명.png'; $out='C:\ssafy\hwasanImage\video'; $ff=(Get-ChildItem -LiteralPath 'C:\AI\ComfyUI_windows_portable\python_embeded\Lib\site-packages\imageio_ffmpeg\binaries' -Filter '*.exe').FullName; $tmp='C:\Users\Unpack\.codex\generated_images\01a29205-ba64-71d3-a6f4-50bbce9abe19\idle-stage1'; $ErrorActionPreference='Stop'
function Read-AlphaBitmap($path) {
$b=[Drawing.Bitmap]::FromFile($path)
$w=$b.Width;$h=$b.Height
$rect=[Drawing.Rectangle]::new(0,0,$w,$h)
$data=$b.LockBits($rect, [Drawing.Imaging.ImageLockMode]::ReadOnly,[Drawing.Imaging.PixelFormat]::Format32bppArgb)
$bytes=[byte[]]::new($w*$h*4)
[Runtime.InteropServices.Marshal]::Copy($data.Scan0,$bytes,0,$bytes.Length)
$b.UnlockBits($data);$b.Dispose()
return ,$bytes
}
function Write-Frame([byte[]]$pixels,[int]$size,[string]$file){
$bmp=[Drawing.Bitmap]::new($size,$size,[Drawing.Imaging.PixelFormat]::Format32bppArgb)
$box=[Drawing.Rectangle]::new(0,0,$size,$size)
$bits=$bmp.LockBits($box,[Drawing.Imaging.ImageLockMode]::WriteOnly,[Drawing.Imaging.PixelFormat]::Format32bppArgb)
[Runtime.InteropServices.Marshal]::Copy($pixels,0,$bits.Scan0,$pixels.Length)
$bmp.UnlockBits($bits)
$bmp.Save($file,[Drawing.Imaging.ImageFormat]::Png);$bmp.Dispose()
}
Add-Type -TypeDefinition @'
using System;
using System.Threading.Tasks;
using System.IO;
public static class Idle {
 const int W=2048;
 static double S(double a,double b,double x){double u=Math.Clamp((x-a)/(b-a),0.0,1.0);return u*u*(3-2*u);}
 static double Mix(double a,double b,double t){return a+(b-a)*t;}
 static int Pix(int x,int y){return ((y+364)*W+(730+x))*4;}
 static void Lids(byte[] original,byte[] frame,double t){
 if(t<=0)return;
 foreach(bool right in new[]{false,true}){
  int min=right?280:107, max=right?414:215;
  for(int x=min;x<=max;x++){
   double u=(x-(right?295:119))/(right?108.0:82.0);
   double v=Math.Clamp(u,0.0,1.0),z=4*v*(1-v);
   double top=right?247-18*v-36*z:233+13*v-32*z;
   double shut=right?263-9*v+14*z:257+11*v+13*z;
   double bottom=right?263-9*v+26*z:257+11*v+27*z;
   double lid=Mix(top,shut,t);
   double outer=right?v:1-v;
   double thick=S(1.005,.9,outer)*(5.6+4.6*outer+3.0*z)*S(0,.22,outer)*(.85+.15*(1-t));
   double edge=S(-.078,0,u)*S(1.078,1,u);
   double inner=S(0,.13,outer);
   double startY=right?Math.Max(197,226-10*v-44*z):Math.Max(204,216+13*v-25*z);
   double endY=bottom+12;
   for(int y=182;y<317;y++) {
    int i=Pix(x,y);
    double mask=edge*S(startY-5,startY+4,y)*S(endY+6,endY-4,y);
    if(mask<=0)continue;
    double skin=Math.Max(S(lid+2,lid-1,y), S(.1,0,v)+S(.9,1,v));
    if(t>.96)skin=1;
    else {
     double lower=Mix(bottom,shut,t*t);
     skin=Math.Max(skin,S(lower-1,lower+2,y)*S(.12,.6,t));
    }
    double lash=inner*S(-.01,.035,u)*S(1.01,.965,u)*S(thick/2+1,thick/2-1,Math.Abs(y-lid));
    double k=S(.0,.26,t)*mask;
    double fade=S(0.0,.25,t)*edge;
    double f=(right?1-v:v);
    double blush=S(200,292,y);
    double shadow=Math.Exp(-Math.Pow((y-lid+8)/9,2))*S(lid+3,lid-2,y);
    double crease= Math.Exp(-Math.Pow((y-lid+14)/2.15,2))*z;
    for(int c=0;c<3;c++){
      double baseCol=c==2?255:c==1?Mix(212,225,f)-blush*14:Mix(178,188,f)-blush*17;
      baseCol-=shadow*(c==2?9:28)+crease*(c==2?11:33);
      double col=Mix(original[i+c],baseCol,skin*k);
      col=Mix(col,c==2?42:c==1?19:15,lash*fade);
      frame[i+c]=(byte)Math.Clamp(col+.5,0,255);
    }
   }
  }
 }
 }
 public static byte[] EyeTest(byte[] pixels,double t) {
 byte[] a=(byte[])pixels.Clone();Lids(pixels,a,t);return a;
 }

 const int D=768;
 static double Breath(double t) {
    double a=2*Math.PI*t;
    return .5-.5*Math.Cos(a+.25*(1-Math.Cos(a))+.035*Math.Sin(2*a));
 }
 static double Blink(double frame){
    return S(58.1,60.8,frame)*S(65.7,61.9,frame);
 }
 public static byte[] Render(byte[] orig,int index) {
    var a=EyeTest(orig,Blink(index));
    var dest=new byte[D*D*4];
    double t=index/100.0, chest=Breath(t), head=Breath(t-.029), arm=Breath(t-.045), wrist=Breath(t-.072), cloth=Breath(t-.082);
    double nod=(head-.14)*.009, twist=(Breath(t-.098)-.1)*.044;
    double moveX=Math.Sin(t*Math.PI*2)*2.8;
    double blink=Blink(index);
    double f=(double)W/D;
    Parallel.For(15,D-15,new ParallelOptions {MaxDegreeOfParallelism=6}, yy=>{
     double y=(yy+.5)*f-.5;
     for(int xx=114;xx<570;xx++) {
      double x=(xx+.5)*f-.5;
      double dy=0,dx=0;
      double neck=766-.23*(x-990);
      double headW=1-S(Math.Min(750,neck-6),Math.Min(826,neck+80),y);
      double torso=S(1400,760,y);
      double expand=S(1220,880,y)*S(720,875,y);
      dx=moveX*torso+Math.Clamp((x-1016)/220,-1,1)*10.6*expand*chest;
      dy=-chest*(torso*22+4.3*expand);
      double belt=S(1410,1180,y)*S(1030,1160,y);
      dy-=belt*3.6*cloth;
      dx+=S(1140,1390,y)*S(1460,1390,y)*Math.Clamp((x-1020)/160,-1,1)*3*cloth;
      double left=S(885-.13*(y-900),785-.13*(y-900),x)*S(805,1020,y);
      double right=S(1150+.15*(y-900),1260+.15*(y-900),x)*S(798,1010,y);
      left*=S(1590,1290,y+Math.Max(x-686,0)*1.38);
      left=Math.Max(left,S(761,666,x)*S(1050,1200,y));
      left*=S(1920,1845,y+.74*x)*S(1640,1560,y);
      right*=S(1390,1290,y);
      double elbow=S(828,1040,y)*S(1265,1040,y);
      double wristW=S(1020,1170,y);
      double ldx=Mix(moveX-12*arm-6*elbow*arm,moveX-7.5*wrist-twist*(y-1220),wristW);
      double ldy=Mix(-22*chest+arm*6*elbow,-12*wrist+twist*(x-686),wristW);
      dx=Mix(dx,ldx,left);
      dy=Mix(dy,ldy,left);
      dx=Mix(dx,moveX+12*arm+6*elbow*arm-4*wrist*wristW,right);
      dy=Mix(dy,Mix(-21*arm,-11*wrist,S(870,1220,y)),right);
      double bob=1.3*blink;
      dx=Mix(dx,moveX*.9+2.2*head-nod*(y-710),headW);
      dy=Mix(dy,-19*head+nod*(x-990)+bob,headW);
      if(y<400) {
        double tip=S(340,125,y);
        dx+=tip*2.3*(Breath(t-.096)-head);
        dy-=tip*1.2*(Breath(t-.096)-head);
      }
      double X=x-dx,Y=y-dy;
      double alpha=0,b=0,g=0,r=0;
      for(int iy=-1;iy<=1;iy++){
       double suby=Y+iy*f/3;int v=(int)suby;double fy=suby-v;
       for(int ix=-1;ix<=1;ix++){
        double subx=X+ix*f/3; int u=(int)subx;double fx=subx-u;
        int p=4*(v*W+u);
        double aa=(1-fx)*(1-fy)*a[p+3],ab=fx*(1-fy)*a[p+7],ac=(1-fx)*fy*a[p+8195],ad=fx*fy*a[p+8199];
        alpha+=aa+ab+ac+ad;
        b+=a[p]*aa+a[p+4]*ab+a[p+8192]*ac+a[p+8196]*ad;
        g+=a[p+1]*aa+a[p+5]*ab+a[p+8193]*ac+a[p+8197]*ad;
        r+=a[p+2]*aa+a[p+6]*ab+a[p+8194]*ac+a[p+8198]*ad;
       }
      }
      if(alpha>4.5) {
       int dst=(yy*D+xx)*4;
       dest[dst]=(byte)(b/alpha+.5);dest[dst+1]=(byte)(g/alpha+.5);dest[dst+2]=(byte)(r/alpha+.5);dest[dst+3]=(byte)(alpha/9+.5);
      }
     }
    });
    return dest;
 }

}
'@
if(!(Test-Path -LiteralPath $tmp)){New-Item -ItemType Directory -Path $tmp|Out-Null}
$orig=Read-AlphaBitmap $src
$frames=Join-Path $tmp 'frames'
if(!(Test-Path -LiteralPath $frames)){New-Item -ItemType Directory -Path $frames|Out-Null}
foreach($n in 0..99) {
$frame=[Idle]::Render($orig,$n)
Write-Frame $frame 768 ("$frames\{0:000}.png" -f $n)
}
(Get-ChildItem -LiteralPath $frames -File).Count
[System.Linq.Enumerable]::SequenceEqual([Idle]::Render($orig,0),[Idle]::Render($orig,100))

```

ComfyUI에 사용한 API 워크플로

```json
{
  "1": {
    "class_type": "VHS_LoadImagesPath",
    "inputs": {
      "directory": "C:/Users/Unpack/.codex/generated_images/01a29205-ba64-71d3-a6f4-50bbce9abe19/idle-stage1/frames",
      "image_load_cap": 100,
      "skip_first_images": 0,
      "select_every_nth": 1
    }
  },
  "2": {
    "class_type": "EmptyImage",
    "inputs": {
      "width": 768,
      "height": 768,
      "batch_size": 1,
      "color": 16315627
    }
  },
  "3": {
    "class_type": "ImageCompositeMasked",
    "inputs": {
      "destination": [
        "1",
        0
      ],
      "source": [
        "2",
        0
      ],
      "mask": [
        "1",
        1
      ],
      "x": 0,
      "y": 0,
      "resize_source": false
    }
  },
  "4": {
    "class_type": "VHS_VideoCombine",
    "inputs": {
      "images": [
        "3",
        0
      ],
      "frame_rate": 25,
      "loop_count": 0,
      "filename_prefix": "video/hwasan_stage1_idle",
      "format": "video/h264-mp4",
      "pix_fmt": "yuv420p",
      "crf": 15,
      "save_metadata": false,
      "trim_to_audio": false,
      "pingpong": false,
      "save_output": true
    }
  }
}
```

GIF 인코딩에 사용한 FFmpeg 옵션

```powershell
& $ff -loglevel error -n -framerate 25 -i "$tmp\frames\%03d.png" -filter_complex "[0:v]split[a][b];[a]palettegen=reserve_transparent=1:transparency_color=000000:stats_mode=full[p];[b][p]paletteuse=dither=bayer:bayer_scale=4:alpha_threshold=122" -loop 0 -gifflags -offsetting-transdiff "$tmp\idle.gif"
```
</details>
