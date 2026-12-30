package app.refract.vpn;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import java.util.*;
final class Sheet {
 final Activity a;final Dialog dialog;
 final LinearLayout panel,actions;
 final int ink=0xffeff6f3,sub=0xffbbc9c4,mint,panelColor;final boolean material;
 final Typeface type;
 String head="",body="";
 String[] rows;boolean[] checked;
 DialogInterface.OnClickListener click;
 DialogInterface.OnMultiChoiceClickListener check;
 View extra;
 int dp(float x){return Math.round(x*a.getResources().getDisplayMetrics().density);}
 Sheet(Activity ctx,boolean md,int accent,int color){
  material=md;mint=accent;panelColor=color;
  a=ctx;dialog=new Dialog(a,android.R.style.Theme_Material_NoActionBar);
  dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
  type=Typeface.createFromAsset(a.getAssets(),"Inter.ttf");
  panel=box();actions=box();
 }
 LinearLayout box(){LinearLayout v=new LinearLayout(a);v.setOrientation(LinearLayout.VERTICAL);return v;}
 GradientDrawable shape(int color,int radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;}
 TextView text(String s,int size,int color){
  TextView v=new TextView(a);v.setText(s);v.setTextColor(color);v.setTextSize(size);v.setTypeface(type);
  v.setGravity(Gravity.CENTER_VERTICAL);return v;
 }
 Sheet setTitle(String s){head=s;return this;}
 Sheet setMessage(String s){body=s;return this;}
 Sheet setView(View v){extra=v;return this;}
 Sheet setItems(String[] s,DialogInterface.OnClickListener l){rows=s;click=l;return this;}
 Sheet setMultiChoiceItems(String[] s,boolean[] flags,DialogInterface.OnMultiChoiceClickListener l){rows=s;checked=flags;check=l;return this;}
 Sheet action(String title,int id,DialogInterface.OnClickListener listener){
  boolean main=id==-1;
  TextView v=text(title,15,main?0xff07382e:mint);v.setGravity(Gravity.CENTER);v.setMinHeight(dp(48));v.setPadding(dp(8),0,dp(8),0);
  v.setBackground(shape(main?mint:0x18ffffff,26));v.setOnClickListener(z->{dialog.dismiss();if(listener!=null)listener.onClick(dialog,id);});
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(6);actions.addView(v,lp);return this;
 }
 Sheet setPositiveButton(String s,DialogInterface.OnClickListener l){return action(s,-1,l);}
 Sheet setNegativeButton(String s,DialogInterface.OnClickListener l){return action(s,-2,l);}
 Sheet setPositiveButton(int i,DialogInterface.OnClickListener l){return setPositiveButton(a.getString(i),l);}
 Sheet setNegativeButton(int i,DialogInterface.OnClickListener l){return setNegativeButton(a.getString(i),l);}
 Sheet setNeutralButton(String s,DialogInterface.OnClickListener l){return action(s,-3,l);}
 void show(){
  if(a.isFinishing()||a.isDestroyed())return;
  Window win=dialog.getWindow();win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
  if(!material){win.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
   WindowManager.LayoutParams attr=win.getAttributes();attr.setBlurBehindRadius(dp(14));win.setAttributes(attr);}
  win.setDimAmount(material?.52f:.29f);win.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
  win.setGravity(Gravity.BOTTOM);win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
  FrameLayout root=new FrameLayout(a);root.setOnClickListener(v->dialog.dismiss());
  panel.setClickable(true);panel.setPadding(dp(18),dp(12),dp(18),dp(12));
  GradientDrawable bg=shape(material?panelColor:0xdf0f1d29,30);if(!material)bg.setStroke(dp(1),0x64ffffff);float r=dp(30);bg.setCornerRadii(new float[]{r,r,r,r,0,0,0,0});panel.setBackground(bg);
  LinearLayout.LayoutParams handle=new LinearLayout.LayoutParams(dp(38),dp(4));handle.gravity=Gravity.CENTER_HORIZONTAL;handle.bottomMargin=dp(12);
  View bar=new View(a);bar.setBackground(shape(0xff8b9b94,3));panel.addView(bar,handle);
  if(!head.isEmpty()){TextView h=text(head,22,ink);h.setPadding(dp(5),dp(4),dp(4),dp(14));h.setMaxLines(3);panel.addView(h);}
  if(!body.isEmpty()){ScrollView scroll=new ScrollView(a);TextView msg=text(body,15,sub);msg.setLineSpacing(dp(4),1);scroll.addView(msg);panel.addView(scroll,new LinearLayout.LayoutParams(-1,-2,1));}
  if(extra!=null)panel.addView(extra,new LinearLayout.LayoutParams(-1,-2,1));
  if(rows!=null){
   ListView list=new ListView(a);list.setDivider(null);list.setVerticalScrollBarEnabled(false);
   class Options extends BaseAdapter {
    ArrayList<Integer> idx=new ArrayList<>();
    void filter(String q){idx.clear();for(int i=0;i<rows.length;i++)if(rows[i].toLowerCase(Locale.ROOT).contains(q.toLowerCase(Locale.ROOT)))idx.add(i);notifyDataSetChanged();}
    public int getCount(){return idx.size();}public Integer getItem(int i){return idx.get(i);}public long getItemId(int i){return getItem(i);}
    public View getView(int i,View old,ViewGroup parent){
     int pos=getItem(i);String[] parts=rows[pos].split("\\n",2);boolean on=checked!=null&&checked[pos];
     LinearLayout item=box();item.setGravity(Gravity.CENTER_VERTICAL);item.setMinimumHeight(dp(58));item.setPadding(dp(16),dp(9),dp(12),dp(9));
     item.setBackground(shape(on?((mint&0xffffff)|0x38000000):material?0x0dffffff:0x18ffffff,material?16:23));
     TextView first=text((on?"✓   ":"")+parts[0],16,on?mint:ink);first.setSingleLine(true);first.setEllipsize(TextUtils.TruncateAt.END);item.addView(first);
     if(parts.length>1){TextView second=text(parts[1],13,sub);second.setMaxLines(2);second.setEllipsize(TextUtils.TruncateAt.END);item.addView(second);}
     return item;
    }
   }
   Options adapter=new Options();adapter.filter("");list.setAdapter(adapter);
   if(rows.length>5){
    EditText search=new EditText(a);search.setHint(a.getPreferences(0).getBoolean("en",false)?"Search":"Поиск");search.setTextSize(16);search.setSingleLine(true);
    search.setTextColor(ink);search.setHintTextColor(sub);search.setPadding(dp(20),0,dp(16),0);search.setBackground(shape(0x1dffffff,26));
    search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int n,int m){}public void onTextChanged(CharSequence s,int st,int n,int m){adapter.filter(s.toString().trim());}public void afterTextChanged(Editable e){}});
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(50));lp.bottomMargin=dp(12);panel.addView(search,lp);
   }
   list.setDivider(new ColorDrawable(0x00000000));list.setDividerHeight(dp(4));
   list.setOnItemClickListener((parent,v,i,id)->{int pos=adapter.getItem(i);if(check==null){dialog.dismiss();click.onClick(dialog,pos);}else{checked[pos]=!checked[pos];check.onClick(dialog,pos,checked[pos]);adapter.notifyDataSetChanged();}});
   panel.addView(list,new LinearLayout.LayoutParams(-1,Math.min(dp(390),rows.length*dp(72)),1));
  }
  panel.addView(actions);
  FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);lp.topMargin=dp(48);
  root.addView(panel,lp);dialog.setContentView(root);
  root.setOnApplyWindowInsetsListener((v,in)->{Insets x=in.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.ime());v.setPadding(x.left,x.top,x.right,x.bottom);return in;});
  win.setLayout(-1,-1);dialog.show();win.setLayout(-1,-1);
  if(!a.getPreferences(0).getBoolean("motion",true))return;panel.setTranslationY(dp(210));panel.setAlpha(.15f);panel.animate().translationY(0).alpha(1).setDuration(320).setInterpolator(new android.view.animation.DecelerateInterpolator(2)).start();
 }
}
