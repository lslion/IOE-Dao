package com.lslion.ioe_tao;

import static android.widget.Toast.LENGTH_SHORT;

import android.net.nsd.NsdServiceInfo;
import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;

import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import com.lslion.ioe_tao.nettyClient.NettyClient;
import com.lslion.ioe_tao.nettyClient.NettyListener;
import com.lslion.ioe_tao.nettyServer.NettyServerListener;
import com.lslion.ioe_tao.nettyServer.EchoServer;
import com.lslion.ioe_tao.nsdClient.NsdClient;
import com.lslion.ioe_tao.nsdServer.NSDServer;

import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelFutureListener;

/**
 * 客戶端連接 Netty 需要通过NSD自动 查找到指定名称，解析 IP地址和端口，再进行Netty连接
 */
public class MainActivity extends AppCompatActivity {

    private static final String TAG = "Client";

    public static final String SERVER_NAME = "AGSystem";
    public static int NSD_PORT = 8088;

    TextView tvNetty;
    TextView tvConnect;

    View vNettyStatus;

    TextView tvServerNetty;
    TextView tvContent;

    View vOpenAppGetCode;

    /**
     * Nsd 客户端搜索
     */
    private NsdClient nsdClient;

    /**
     * Netty 客户端连接处理
     */
    private NettyClient mNettyClient;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvNetty = findViewById(R.id.tvNetty);
        tvConnect = findViewById(R.id.tvConnect);
        vNettyStatus = findViewById(R.id.vNettyStatus);

        tvServerNetty = findViewById(R.id.tvNetty);
        tvContent = findViewById(R.id.tvContent);
        vOpenAppGetCode = findViewById(R.id.vOpenAppGetCode);
        findViewById(R.id.btnServerSend).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sendMsgToClient();
            }
        });


        findViewById(R.id.btnClient).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                searchNsdServer();
            }
        });

        findViewById(R.id.btnServer).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                registerNsdServer();
                initNetty();
            }
        });

        findViewById(R.id.btnSend).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sendMsgToServer();
            }
        });


    }

    private void sendMsgToServer() {

        if (!mNettyClient.getConnectStatus()) {
            Toast.makeText(getApplicationContext(), "未连接,请先连接", LENGTH_SHORT).show();
        } else {
            final String msg = "你不是我兄dei，这条消息 来自NettyClient";


            mNettyClient.sendMsgToServer(msg, new ChannelFutureListener() {
                @Override
                public void operationComplete(ChannelFuture channelFuture) throws Exception {
                    if (channelFuture.isSuccess()) {                //4
                        Log.d(TAG, "Write auth successful");
                    } else {
                        Log.d(TAG, "Write auth error");
                    }
                }
            });
        }
    }

    /**
     * 通過 Nsd 搜索註冊過的服務端名称 解析后拿到 IP 和端口 ，進行 NettySocket 的連接
     */
    private void searchNsdServer() {

        nsdClient = new NsdClient(MainActivity.this, SERVER_NAME, new NsdClient.IServerFound() {
            @Override
            public void onServerFound(NsdServiceInfo info, int port) {
                if (info != null) {
                    String hostAddress = info.getHost().getHostAddress();

                    tvConnect.setText("NSD查询到指定服务器信息：\n" + info.toString());

                    //获取到指定的地址，进行Netty的连接
                    connectNettyServer(hostAddress, port);

                    if (info.getServiceName().equals(SERVER_NAME)) {
                        //掃描到對應後過後停止Nsd掃描
                        nsdClient.stopNSDServer();
                    }
                }
            }

            @Override
            public void onServerFail() {

            }
        });

        nsdClient.startNSDClient();
    }


    /**
     * 连接Netty 服务端
     *
     * @param host 服务端地址
     * @param port 服务端端口 默认两端约定一致
     */
    private void connectNettyServer(String host, int port) {

        mNettyClient = new NettyClient(host, port);

        Log.i(TAG, "connectNettyServer");
        if (!mNettyClient.getConnectStatus()) {
            mNettyClient.setListener(new NettyListener() {
                @Override
                public void onMessageResponse(Object msg) {
                    Log.i(TAG, "onMessageResponse:" + msg);
                    /**
                     *   接收服务端发送过来的 json数据解析
                     */
                    // TODO: 2018/6/1  do something
                    // QueueShowBean    queueShowBean = JSONObject.parseObject((String) msg, QueueShowBean.class);

                    //需要在主线程中刷新
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {

                            Toast.makeText(MainActivity.this, msg + "", Toast.LENGTH_SHORT).show();

                            tvNetty.setText("Client received:" + msg);
                        }
                    });


                }

                @Override
                public void onServiceStatusConnectChanged(int statusCode) {
                    /**
                     * 回调执行还在子线程中
                     */
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (statusCode == NettyListener.STATUS_CONNECT_SUCCESS) {
                                Log.e(TAG, "STATUS_CONNECT_SUCCESS:");
                                vNettyStatus.setSelected(true);
                            } else {
                                Log.e(TAG, "onServiceStatusConnectChanged:" + statusCode);
                                vNettyStatus.setSelected(false);
                            }
                        }
                    });

                }
            });

            mNettyClient.connect();//连接服务器
        }
    }

    /**
     * 开启Socket 服务需要开启一个线程处理，等待客户端连接
     */
    private void initNetty() {

        if (!EchoServer.getInstance().isServerStart()) {
            new NettyThread().start();
        }

    }


    class NettyThread extends Thread {
        @Override
        public void run() {
            super.run();

            EchoServer.getInstance().setListener(new NettyServerListener() {
                @Override
                public void onMessageResponse(Object msg) {

                    Log.i(TAG, "Server received: " + (String) msg);

                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {

                            tvContent.setText("Server received: " + msg);

                            Toast.makeText(MainActivity.this, String.valueOf(msg), LENGTH_SHORT).show();
                        }
                    });

                }

                @Override
                public void onChannel(Channel channel) {
                    //设置通道连接到封装的类中
                    EchoServer.getInstance().setChannel(channel);

                    Log.i(TAG, "建立连接 onChannel(): " + "接收(" + channel.toString() + ")");

                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            tvNetty.setText("接收:(" + channel.toString() + ")");

                        }
                    });
                }

                @Override
                public void onStartServer() {
                    Log.i(TAG, "Netty Server started 已开启");
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(getApplicationContext(), "Netty Server 已開啟", LENGTH_SHORT).show();
                        }
                    });

                }

                @Override
                public void onStopServer() {
                    Log.i(TAG, "Netty Server started 已开启");
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(getApplicationContext(), "Netty Server 未連接", LENGTH_SHORT).show();

                        }
                    });
                }

                @Override
                public void onServiceStatusConnectChanged(int statusCode) {

                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (statusCode == NettyListener.STATUS_CONNECT_SUCCESS) {
                                Log.i(TAG, "STATUS_CONNECT_SUCCESS:");
                                //标记连接的状态
                                vOpenAppGetCode.setSelected(true);
                            } else {
                                Log.i(TAG, "onServiceStatusConnectChanged:" + statusCode);
                                tvNetty.setText("接收:");
                                vOpenAppGetCode.setSelected(false);

                            }
                        }
                    });
                }
            });
            //入口 开启Netty Server
            EchoServer.getInstance().start();
        }
    }


    /**
     * 服务器端注册一个可供NSD探测到的网络 Ip 地址，便于给展示叫号机连接此socket
     */
    Runnable nsdServerRunnable = new Runnable() {
        @Override
        public void run() {

            NSDServer nsdServer = new NSDServer();
            nsdServer.startNSDServer(MainActivity.this, SERVER_NAME, NSD_PORT);

            nsdServer.setRegisterState(new NSDServer.IRegisterState() {
                @Override
                public void onServiceRegistered(NsdServiceInfo serviceInfo) {
                    Log.i(TAG, "已注册服务onServiceRegistered: " + serviceInfo.toString());
                    //已经注册可停止该服务
//                    nsdServer.stopNSDServer();
                }
                @Override
                public void onRegistrationFailed(NsdServiceInfo serviceInfo, int errorCode) {

                }
                @Override
                public void onServiceUnregistered(NsdServiceInfo serviceInfo) {

                }
                @Override
                public void onUnregistrationFailed(NsdServiceInfo serviceInfo, int errorCode) {

                }
            });
        }
    };

    private void registerNsdServer() {

        new Thread(nsdServerRunnable).start();
    }


    /**
     * 测试发送给客户端的消息
     */
    private void sendMsgToClient() {
        if (!EchoServer.getInstance().getConnectStatus()) {
            Toast.makeText(getApplicationContext(), "未连接,请先连接", LENGTH_SHORT).show();
        } else {
            final String msg = "我是你兄dei，这条消息 来自NettyServer";
            if (TextUtils.isEmpty(msg.trim())) {
                return;
            }
            EchoServer.getInstance().sendMsgToServer(msg, new ChannelFutureListener() {
                @Override
                public void operationComplete(ChannelFuture channelFuture) throws Exception {
                    if (channelFuture.isSuccess()) {
                        Log.i(TAG, "Write auth successful");

                    } else {
                        Log.i(TAG, "Write auth error");
                    }
                }
            });

        }
    }

}
