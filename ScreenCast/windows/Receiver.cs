using System;
using System.IO;
using System.IO.Ports;
using System.Drawing;
using System.Windows.Forms;
using System.Threading;
using System.Security.Cryptography;
using System.Text;
using System.Linq;

static class Protocol {
 public const int Max=512*1024;
 public static byte[] ReadExact(Stream s,int n){byte[] b=new byte[n];for(int i=0;i<n;){int r=s.Read(b,i,n-i);if(r<=0)throw new EndOfStreamException();i+=r;}return b;}
 public static bool Accept(Stream s,string pin){return Encoding.ASCII.GetString(ReadExact(s,11))=="SCBT1"+pin;}
 public static byte[] Frame(Stream s){byte[] h=ReadExact(s,4);int n=(h[0]<<24)|(h[1]<<16)|(h[2]<<8)|h[3];if(n<4||n>Max)throw new IOException("Imagen no válida");byte[] b=ReadExact(s,n);if(b[0]!=255||b[1]!=216||b[n-2]!=255||b[n-1]!=217)throw new IOException("JPEG inválido");return b;}
 public static Bitmap Decode(byte[] b){using(var m=new MemoryStream(b))using(var img=Image.FromStream(m,true,true)){if(img.Width>1280||img.Height>1280)throw new IOException("Resolución no válida");return new Bitmap(img);}}
 public static string Pin(){using(var r=RandomNumberGenerator.Create()){byte[] b=new byte[4];uint n;do{r.GetBytes(b);n=BitConverter.ToUInt32(b,0);}while(n>=4294000000U);return (n%1000000U).ToString("D6");}}
}
sealed class Receiver : Form {
 readonly ComboBox ports=new ComboBox();readonly Label code=new Label(),status=new Label();
 readonly Button start=new Button(),stop=new Button(),refresh=new Button(),full=new Button();
 readonly PictureBox video=new PictureBox();readonly FlowLayoutPanel bar=new FlowLayoutPanel();
 readonly System.Windows.Forms.Timer timer=new System.Windows.Forms.Timer();
 readonly object gate=new object();SerialPort port;Bitmap latest;volatile bool stopping;volatile string message="Sin conexión";Thread worker;bool fullscreen;
 public Receiver(){
  Text="ScreenCast V01.01.05 — Bluetooth";Size=new Size(970,710);MinimumSize=new Size(660,470);StartPosition=FormStartPosition.CenterScreen;
  BackColor=Color.FromArgb(246,249,254);Font=new Font("Segoe UI",10);
  bar.Dock=DockStyle.Top;bar.Height=96;bar.Padding=new Padding(10);bar.WrapContents=true;bar.AutoScroll=true;bar.BackColor=Color.White;
  ports.Width=110;ports.DropDownStyle=ComboBoxStyle.DropDownList;refresh.Text="Actualizar COM";refresh.AutoSize=true;start.Text="Iniciar receptor";start.AutoSize=true;stop.Text="Detener";stop.AutoSize=true;full.Text="Pantalla completa";full.AutoSize=true;
  code.AutoSize=true;code.Font=new Font("Segoe UI",23,FontStyle.Bold);code.Text="------";status.AutoSize=true;status.Padding=new Padding(5,6,0,0);
  bar.Controls.Add(new Label{Text="COM entrante:",AutoSize=true,Padding=new Padding(0,8,0,0)});bar.Controls.Add(ports);bar.Controls.Add(refresh);bar.Controls.Add(start);bar.Controls.Add(stop);bar.Controls.Add(full);bar.Controls.Add(code);bar.Controls.Add(status);
  video.Dock=DockStyle.Fill;video.SizeMode=PictureBoxSizeMode.Zoom;video.BackColor=Color.FromArgb(17,26,42);Controls.Add(video);Controls.Add(bar);
  refresh.Click+=(s,e)=>RefreshPorts();start.Click+=(s,e)=>Begin();stop.Click+=(s,e)=>End();full.Click+=(s,e)=>ToggleFull();KeyPreview=true;KeyDown+=(s,e)=>{if(e.KeyCode==Keys.Escape&&fullscreen)ToggleFull();};
  timer.Interval=80;timer.Tick+=(s,e)=>Render();timer.Start();RefreshPorts();Render();FormClosing+=(s,e)=>{timer.Stop();End();if(video.Image!=null)video.Image.Dispose();};
 }
 void RefreshPorts(){string previous=ports.Text;ports.Items.Clear();ports.Items.AddRange(SerialPort.GetPortNames().OrderBy(x=>x).Cast<object>().ToArray());if(ports.Items.Contains(previous))ports.SelectedItem=previous;else if(ports.Items.Count>0)ports.SelectedIndex=0;}
 void Begin(){if(worker!=null&&worker.IsAlive)return;if(ports.SelectedItem==null){MessageBox.Show("Configura un puerto COM entrante de Bluetooth en Windows.");return;}string pin=Protocol.Pin(),name=ports.Text;code.Text=pin;stopping=false;message="Abriendo "+name;worker=new Thread(()=>Receive(name,pin)){IsBackground=true};worker.Start();Render();}
 void Receive(string name,string pin){
  SerialPort p=null;try{p=new SerialPort(name,115200,Parity.None,8,StopBits.One);p.Handshake=Handshake.None;p.ReadTimeout=1000;p.WriteTimeout=3000;lock(gate){if(stopping)return;port=p;}p.Open();message="Esperando celular";
  // SerialPort.Read may time out while no device is connected. Preserve partial reads.
  using(var s=new SerialInput(p,()=>stopping)){if(!Protocol.Accept(s,pin)){p.Write(new byte[]{21},0,1);throw new IOException("Código incorrecto. Inicia otra sesión.");}p.Write(new byte[]{6},0,1);message="Bluetooth conectado — esperando imagen";
   while(!stopping){using(Bitmap decoded=Protocol.Decode(Protocol.Frame(s))){Bitmap next=new Bitmap(decoded);lock(gate){if(stopping){next.Dispose();break;}if(latest!=null)latest.Dispose();latest=next;}}message="Transmitiendo por Bluetooth";}
  }
  }catch(Exception e){if(!stopping)message=e.Message;}finally{if(p!=null){try{p.Close();}catch{}p.Dispose();}lock(gate){port=null;}}
 }
 void End(){stopping=true;message="Sesión finalizada";code.Text="------";SerialPort p;lock(gate){p=port;if(latest!=null){latest.Dispose();latest=null;}}if(p!=null)new Thread(()=>{try{p.Close();}catch{}}){IsBackground=true}.Start();if(video.Image!=null){video.Image.Dispose();video.Image=null;}}
 void Render(){bool active=worker!=null&&worker.IsAlive;start.Enabled=!active;ports.Enabled=!active;refresh.Enabled=!active;stop.Enabled=active;status.Text=message;Bitmap b=null;lock(gate){if(latest!=null){b=latest;latest=null;}}if(b!=null){if(stopping)b.Dispose();else{Image old=video.Image;video.Image=b;if(old!=null)old.Dispose();}}if(!active){code.Text="------";if(video.Image!=null){video.Image.Dispose();video.Image=null;}}}
 void ToggleFull(){fullscreen=!fullscreen;bar.Visible=!fullscreen;FormBorderStyle=fullscreen?FormBorderStyle.None:FormBorderStyle.Sizable;WindowState=fullscreen?FormWindowState.Maximized:FormWindowState.Normal;}
 sealed class SerialInput:Stream{
  readonly SerialPort p;readonly Func<bool> stop;DateTime last=DateTime.UtcNow;bool started;
  public SerialInput(SerialPort p,Func<bool> stop){this.p=p;this.stop=stop;}
  public override int Read(byte[] b,int o,int n){while(!stop()){try{int r=p.Read(b,o,n);if(r>0){started=true;last=DateTime.UtcNow;return r;}}catch(TimeoutException){if(started&&(DateTime.UtcNow-last).TotalSeconds>20)throw new IOException("Conexión interrumpida. Inicia otra sesión.");}}throw new EndOfStreamException();}
  public override bool CanRead{get{return true;}}public override bool CanSeek{get{return false;}}public override bool CanWrite{get{return false;}}public override long Length{get{throw new NotSupportedException();}}public override long Position{get{throw new NotSupportedException();}set{throw new NotSupportedException();}}public override void Flush(){}public override long Seek(long a,SeekOrigin b){throw new NotSupportedException();}public override void SetLength(long n){throw new NotSupportedException();}public override void Write(byte[] b,int o,int n){throw new NotSupportedException();}
 }
 [STAThread]static int Main(string[] args){
  if(args.Length>0&&args[0]=="--test"){try{byte[] hello=Encoding.ASCII.GetBytes("SCBT1012345");using(var m=new MemoryStream(hello))if(!Protocol.Accept(m,"012345"))return 1;using(var m=new MemoryStream(hello))if(Protocol.Accept(m,"999999"))return 2;
  using(var jpeg=new MemoryStream()){using(var b=new Bitmap(16,16)){b.Save(jpeg,System.Drawing.Imaging.ImageFormat.Jpeg);}byte[] data=jpeg.ToArray();using(var stream=new MemoryStream()){int n=data.Length;stream.Write(new byte[]{(byte)(n>>24),(byte)(n>>16),(byte)(n>>8),(byte)n},0,4);stream.Write(data,0,n);stream.Position=0;using(var img=Protocol.Decode(Protocol.Frame(stream)))if(img.Width!=16||img.Height!=16)return 3;}}
  using(var m=new MemoryStream(new byte[]{127,0,0,0})){try{Protocol.Frame(m);return 4;}catch(IOException){}}
  return 0;}catch{return 5;}}
  Application.EnableVisualStyles();Application.SetCompatibleTextRenderingDefault(false);Application.Run(new Receiver());return 0;
 }
}