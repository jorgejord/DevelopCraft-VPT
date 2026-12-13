"""Local, user-initiated controls for Minecraft Java 26.3."""
from pathlib import Path
import os,time,threading,webbrowser,sys,tkinter as tk
from tkinter import messagebox
from http.server import ThreadingHTTPServer
ROOT=Path(__file__).resolve().parent.parent
APP=ROOT/'app'
sys.path.insert(0,str(APP))
import view
def session():
    try:
        p=APP/'session.state'
        if abs(time.time()-p.stat().st_mtime)<6:return p.read_text('utf8').strip()
    except OSError:pass
    return 'OFF'
def signal(name):
    if name not in {'journey','resume','halt','study'}:raise ValueError(name)
    (APP/(name+'.once')).touch()
def settings(sell,nether):
    for name,enable in [('sale',sell),('nether',nether)]:
        p=APP/('allow-'+name+'.flag')
        if enable:p.touch()
        else:p.unlink(missing_ok=True)
def run():
    app=tk.Tk()
    app.title('DevelopCraft   •   Minecraft Java 26.3')
    bg='#101920';fg='#eff4f5';accent='#76e0cc'
    app.configure(bg=bg,padx=20,pady=16)
    app.resizable(False,False)
    font=('Leelawadee UI',11)
    def label(text,**kwargs):
        a=tk.Label(app,text=text,anchor='w',fg=kwargs.pop('color',fg),bg=bg,font=kwargs.pop('font',font),**kwargs)
        a.pack(fill='x',pady=3)
        return a
    label('VPT   /   DevelopCraft',font=('Segoe UI',18,'bold'),color=accent)
    status=label('',width=54)
    label('เข้า Survival Classic SMP ด้วยบัญชีตัวเองแล้วปิดแชตกับเมนูก่อนเริ่ม',color='#c5d6e0')
    sell=tk.BooleanVar(value=False);nether=tk.BooleanVar(value=False)
    for text,var in [('อนุญาตขายหินและเศษวัสดุส่วนเกินผ่าน /sell',sell),('อนุญาตเข้า Nether เมื่อได้ของเพชรครบ 9 ชิ้น',nether)]:
        tk.Checkbutton(app,text=text,variable=var,fg=fg,bg=bg,selectcolor='#224343',activebackground=bg,activeforeground=accent,font=font,anchor='w').pack(fill='x')
    label('ตัวเลือกใช้เมื่อกดเริ่มหรือทำต่อครั้งถัดไป',color='#a0b9cc')
    note=label('',wraplength=485,justify='left',height=2,color='#ffdb9e')
    def send(name):
        if name=='halt':
            signal('halt');note.config(text='ส่งคำขอหยุดแล้ว ตรวจสถานะด้านบน');return
        if session()!='SMP':
            note.config(text='ต้องเข้า Classic SMP ก่อน และหยุดงานเดิมให้เรียบร้อย');return
        if name in ('journey','resume'):
            settings(sell.get(),nether.get())
        signal(name)
        note.config(text='ส่งคำขอแล้ว ดูรายละเอียดใน app/client.log')
    def copy():
        app.clipboard_clear();app.clipboard_append('-javaagent:'+str(APP/'WatchVPT.jar'))
        note.config(text='คัดลอกแล้ว วางต่อท้าย JVM Arguments ของโปรไฟล์แยก โดยเว้นวรรคก่อนวาง')
    server=None
    def live():
        nonlocal server
        if not server:
            try:server=ThreadingHTTPServer(('127.0.0.1',view.port),view.App)
            except OSError:
                messagebox.showwarning('VPT','พอร์ต 8765 ถูกใช้อยู่ ปิดตัวดูสดเก่าหรือโปรแกรมที่ใช้พอร์ตนี้ก่อน');return
            threading.Thread(target=server.serve_forever,daemon=True).start()
        webbrowser.open_new_tab('http://127.0.0.1:8765/')
    def button(text,fn,color):
        tk.Button(app,text=text,command=fn,bg=color,fg='#0a2024',font=font,relief='flat',cursor='hand2',pady=5).pack(fill='x',pady=3)
    button('คัดลอก JVM Argument สำหรับติดตั้ง',copy,'#cbd5dd')
    button('เริ่มภารกิจใหม่   /rtp → Resource → ฟาร์ม',lambda:send('journey'),accent)
    button('ทำต่อหลังหยุดในโลกเดิม',lambda:send('resume'),'#a3d7e9')
    button('เรียนคำสั่งดูข้อมูล   F7',lambda:send('study'),'#cbd5dd')
    button('เปิดเว็บดูสด',live,'#b8d5ff')
    button('หยุดบอตและคืนการควบคุม',lambda:send('halt'),'#ffad98')
    label('ปิดหน้าต่างนี้จะหยุดบอตและปิดเว็บดูสด',color='#a0b9cc')
    captions={'OFF':'รอเกมที่เปิดด้วยโปรไฟล์ VPT','WAIT':'รอเข้าเซิร์ฟเวอร์','LOBBY':'รอเข้า Survival Classic SMP','SMP':'อยู่ใน SMP • บอตหยุดอยู่','TRAVEL':'กำลังวาร์ป','FARM':'บอตกำลังทำงาน','LEARN':'กำลังเรียนคำสั่ง','VPT':'กำลังทดสอบโมเดล'}
    def refresh():
        status.config(text=captions.get(session(),'กำลังอ่านสถานะ...'))
        app.after(1000,refresh)
    def close():
        if session()!='OFF':signal('halt')
        if server:server.shutdown();server.server_close()
        app.destroy()
    app.protocol('WM_DELETE_WINDOW',close)
    refresh();app.mainloop()
if __name__=='__main__':run()
