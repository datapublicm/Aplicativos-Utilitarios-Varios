using System;
using System.IO;
using System.Runtime.InteropServices;
using System.Threading;

sealed class NativeBluetooth : IDisposable {
 const int AF_BTH=32, SOCK_STREAM=1, RFCOMM=3, NS_BTH=16, SOL_SOCKET=0xffff;
 static readonly IntPtr Invalid=new IntPtr(-1);
 public static readonly Guid ServiceId=new Guid("8bb4d6a1-7d2d-4d8c-8ed0-6bc8341e9d74");
 [StructLayout(LayoutKind.Sequential,Pack=1)] internal struct Address {public ushort Family;public ulong Radio;public Guid Service;public uint Port;}
 [StructLayout(LayoutKind.Sequential)] internal struct SocketAddress {public IntPtr Address;public int Length;}
 [StructLayout(LayoutKind.Sequential)] internal struct CsAddr {public SocketAddress Local,Remote;public int Type,Protocol;}
 [StructLayout(LayoutKind.Sequential,CharSet=CharSet.Unicode)] internal struct Query {
  public int Size;public string Name;public IntPtr ClassId,Version;public string Comment;public int Namespace;public IntPtr Provider;public string Context;public int ProtocolCount;public IntPtr Protocols;public string QueryString;public int AddressCount;public IntPtr Addresses;public int OutputFlags;public IntPtr Blob;
 }
 [DllImport("ws2_32.dll")] static extern int WSAStartup(ushort version,IntPtr data);
 [DllImport("ws2_32.dll")] static extern int WSACleanup();
 [DllImport("ws2_32.dll")] static extern int WSAGetLastError();
 [DllImport("ws2_32.dll")] static extern IntPtr socket(int family,int type,int protocol);
 [DllImport("ws2_32.dll")] static extern int closesocket(IntPtr s);
 [DllImport("ws2_32.dll")] static extern int bind(IntPtr s,ref Address a,int len);
 [DllImport("ws2_32.dll")] static extern int getsockname(IntPtr s,ref Address a,ref int len);
 [DllImport("ws2_32.dll")] static extern int listen(IntPtr s,int backlog);
 [DllImport("ws2_32.dll")] static extern IntPtr accept(IntPtr s,IntPtr addr,IntPtr len);
 [DllImport("ws2_32.dll")] static extern int ioctlsocket(IntPtr s,uint cmd,ref uint value);
 [DllImport("ws2_32.dll")] static extern int setsockopt(IntPtr s,int level,int option,ref int value,int size);
 [DllImport("ws2_32.dll",CharSet=CharSet.Unicode,EntryPoint="WSASetServiceW",ExactSpelling=true)] static extern int WSASetService(ref Query q,int operation,int flags);
 [DllImport("ws2_32.dll")] static extern int recv(IntPtr s,[Out] byte[] b,int len,int flags);
 [DllImport("ws2_32.dll")] static extern int send(IntPtr s,byte[] b,int len,int flags);
 IntPtr listener=Invalid;IntPtr address=IntPtr.Zero,cls=IntPtr.Zero,cs=IntPtr.Zero;Query query;bool started,registered;
 static IOException Error(string action){int e=WSAGetLastError();return new IOException(action+" (Windows "+e+"). Comprueba Bluetooth, emparejamiento y controladores.");}
 static void Check(int result,string action){if(result!=0)throw Error(action);}
 public static bool LayoutTest(){return Marshal.SizeOf(typeof(Address))==30&&Marshal.OffsetOf(typeof(Address),"Radio").ToInt32()==2&&Marshal.OffsetOf(typeof(Address),"Port").ToInt32()==26&&Marshal.SizeOf(typeof(CsAddr))==(IntPtr.Size==8?40:24)&&Marshal.SizeOf(typeof(Query))==(IntPtr.Size==8?120:60);}
 public NativeBluetooth(){
  IntPtr data=Marshal.AllocHGlobal(512);
  try{int r=WSAStartup(0x0202,data);if(r!=0)throw new IOException("Winsock: "+r);started=true;}finally{Marshal.FreeHGlobal(data);}
  try{
   listener=socket(AF_BTH,SOCK_STREAM,RFCOMM);if(listener==Invalid)throw Error("Bluetooth clásico no disponible");
   int yes=1;Check(setsockopt(listener,RFCOMM,unchecked((int)0x80000001),ref yes,4),"Autenticación Bluetooth");
   Check(setsockopt(listener,RFCOMM,2,ref yes,4),"Cifrado Bluetooth");
   Address local=new Address{Family=AF_BTH,Port=uint.MaxValue};int len=Marshal.SizeOf(typeof(Address));
   Check(bind(listener,ref local,len),"No se pudo abrir RFCOMM");Check(getsockname(listener,ref local,ref len),"Canal RFCOMM");Check(listen(listener,1),"Escucha RFCOMM");
   uint nonblocking=1;Check(ioctlsocket(listener,0x8004667e,ref nonblocking),"Modo de escucha");
   address=Marshal.AllocHGlobal(Marshal.SizeOf(typeof(Address)));Marshal.StructureToPtr(local,address,false);
   cls=Marshal.AllocHGlobal(16);Marshal.StructureToPtr(ServiceId,cls,false);
   CsAddr info=new CsAddr{Local=new SocketAddress{Address=address,Length=len},Type=SOCK_STREAM,Protocol=RFCOMM};
   cs=Marshal.AllocHGlobal(Marshal.SizeOf(typeof(CsAddr)));Marshal.StructureToPtr(info,cs,false);
   query=new Query{Size=Marshal.SizeOf(typeof(Query)),Name="ScreenCast Bluetooth",ClassId=cls,Comment="ScreenCast private screen receiver",Namespace=NS_BTH,AddressCount=1,Addresses=cs};
   Check(WSASetService(ref query,0,0),"No se pudo anunciar ScreenCast");registered=true;
  }catch{Dispose();throw;}
 }
 public Stream Wait(Func<bool> stop){
  while(!stop()){
   IntPtr peer=accept(listener,IntPtr.Zero,IntPtr.Zero);
   if(peer!=Invalid){
    try{uint blocking=0;Check(ioctlsocket(peer,0x8004667e,ref blocking),"Modo conexión");int ms=1000;Check(setsockopt(peer,SOL_SOCKET,0x1006,ref ms,4),"Tiempo de lectura");Check(setsockopt(peer,SOL_SOCKET,0x1005,ref ms,4),"Tiempo de escritura");return new Peer(peer,stop);}
    catch{closesocket(peer);throw;}
   }
   int e=WSAGetLastError();if(e!=10035)throw new IOException("Error al recibir Bluetooth (Windows "+e+")");Thread.Sleep(100);
  }
  throw new OperationCanceledException();
 }
 public void Dispose(){if(registered){WSASetService(ref query,2,0);registered=false;}if(listener!=Invalid){closesocket(listener);listener=Invalid;}if(address!=IntPtr.Zero){Marshal.FreeHGlobal(address);address=IntPtr.Zero;}if(cls!=IntPtr.Zero){Marshal.FreeHGlobal(cls);cls=IntPtr.Zero;}if(cs!=IntPtr.Zero){Marshal.FreeHGlobal(cs);cs=IntPtr.Zero;}if(started){WSACleanup();started=false;}}
 sealed class Peer:Stream {
  IntPtr s;readonly Func<bool> stop;DateTime last=DateTime.UtcNow;
  public Peer(IntPtr socket,Func<bool> stopping){s=socket;stop=stopping;}
  public override int Read(byte[] b,int o,int n){if(n==0)return 0;byte[] tmp=o==0?b:new byte[n];while(!stop()){int r=recv(s,tmp,n,0);if(r>0){if(o!=0)Buffer.BlockCopy(tmp,0,b,o,r);last=DateTime.UtcNow;return r;}if(r==0)return 0;int e=WSAGetLastError();if((e!=10060&&e!=10035)||(DateTime.UtcNow-last).TotalSeconds>30)throw new IOException("Conexión Bluetooth interrumpida (Windows "+e+")");}throw new OperationCanceledException();}
  public override void Write(byte[] b,int o,int n){while(n>0&&!stop()){byte[] tmp=new byte[n];Buffer.BlockCopy(b,o,tmp,0,n);int r=send(s,tmp,n,0);if(r<=0)throw Error("Error de envío Bluetooth");o+=r;n-=r;}if(n>0)throw new OperationCanceledException();}
  protected override void Dispose(bool disposing){if(s!=Invalid){closesocket(s);s=Invalid;}base.Dispose(disposing);}
  public override bool CanRead{get{return true;}}public override bool CanWrite{get{return true;}}public override bool CanSeek{get{return false;}}public override long Length{get{throw new NotSupportedException();}}public override long Position{get{throw new NotSupportedException();}set{throw new NotSupportedException();}}public override void Flush(){}public override long Seek(long a,SeekOrigin b){throw new NotSupportedException();}public override void SetLength(long n){throw new NotSupportedException();}
 }
}
