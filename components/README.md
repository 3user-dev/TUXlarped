# components/

Сюда кладутся ваши архивы с компонентами (любые имена, лишь бы `.7z`):

    box64.7z   dxvk.7z   vkd3d.7z   wined3d.7z   turnip.7z

Внутри — файлы `*.tzst` вида `dxvk-2.6.1.tzst`, `box64-0.4.5.tzst`, `turnip-26.0.3.tzst`.
Workflow сам распакует их и упакует в APK; при первом запуске лаунчер установит их в рантайм.
Какую версию использовать — выбирается в `overlay/java/com/tuxlarped/TuxConfig.java`.
