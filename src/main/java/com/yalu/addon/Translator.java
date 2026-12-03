package com.yalu.addon;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import meteordevelopment.meteorclient.addons.AddonManager;
import meteordevelopment.meteorclient.addons.MeteorAddon;
import net.minecraft.client.Minecraft;
import net.minecraft.locale.Language;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.function.BiConsumer;

public class Translator {
    private final JsonObject langJson = new JsonObject();
    private Map<String, String> currentLangStrings = null;
    public String Translate(String key,String name) {
        String value = this.currentLangStrings.get(key);
        if(value != null){
            return value;
        }else{
            Gson gson = new GsonBuilder().setPrettyPrinting().create();
            langJson.addProperty(key,name);
            Path path = Paths.get("lang.json");
            try (BufferedWriter writer = Files.newBufferedWriter(path)) {
                gson.toJson(langJson, writer);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
        return name;
    }

    /**
     * 插件在语言文件键名和文件名里使用的包名。
     * 与 ModuleMixin / SettingMixin 拼键名的规则保持一致：空格换 "-"，Meteor Client 历史遗留为 "Meteor"。
     */
    public static String packageName(MeteorAddon addon) {
        String name = addon.name.replace(" ", "-");
        if (name.equals("Meteor-Client")) {
            return "Meteor";
        }
        return name;
    }

    /**
     * 语言文件名。Identifier 的资源路径只允许 [a-z0-9_./-]，所以统一转小写并把非法字符替换掉。
     * 例如 Meteor -> meteor.json，Meteor+ -> meteor-plus.json。
     */
    private static String fileName(MeteorAddon addon) {
        return packageName(addon)
            .toLowerCase(Locale.ROOT)
            .replace("+", "-plus")
            .replaceAll("[^a-z0-9_.-]", "_");
    }

    public void reload(ResourceManager manager)
    {
        if (this.currentLangStrings != null) return;
        //从mixin获取管理器然后获取当前语言的语言代码，然后加载翻译文件
//		//这个方法会将语言文件内的键值对赋值给currentLangStrings（这是个HASHMAP（键值对））

        HashMap<String, String> currentLangStrings = new HashMap<>();
        loadTranslations(manager, getCurrentLangCode(),currentLangStrings::put);



        //设置不可变的map 也就是说现在这个currentLangStrings就是当前语言的键值对翻译了
        this.currentLangStrings =
            Collections.unmodifiableMap(currentLangStrings);
    }

    private Iterable<String> getCurrentLangCode() {

        String mainLangCode = Minecraft.getInstance().getLanguageManager()
            .getSelected().toLowerCase();


        return Collections.singleton(mainLangCode);
    }

    private void loadTranslations(ResourceManager manager,
                                  Iterable<String> langCodes, BiConsumer<String, String> entryConsumer)
    {
        //遍历所有已经获取的语言代码
        for(String langCode : langCodes)
        {
            //遍历当前安装的插件，只加载各自包名对应的语言文件
            for(MeteorAddon addon : AddonManager.ADDONS)
            {
                //设置路径：lang/<语言代码>/<包名>.json
                String langFilePath = "lang/" + langCode + "/" + fileName(addon) + ".json";

                //注册语言ID
                Identifier langId = Identifier.fromNamespaceAndPath("yalu", langFilePath);

                for(Resource resource : manager.getResourceStack(langId))
                    try(InputStream stream = resource.open())
                    {
                        Language.loadFromJson(stream, entryConsumer);

                    }catch(IOException e)
                    {
                        System.out.println("Failed to load translations for "
                            + langCode + " from pack " + resource.sourcePackId());
                        e.printStackTrace();
                    }
            }
        }
    }
}
