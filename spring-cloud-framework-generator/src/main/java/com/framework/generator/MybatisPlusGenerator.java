package com.framework.generator;

import com.baomidou.mybatisplus.generator.FastAutoGenerator;
import com.baomidou.mybatisplus.generator.config.OutputFile;
import com.baomidou.mybatisplus.generator.engine.VelocityTemplateEngine;

import java.util.Collections;

/**
 * MyBatis-Plus 代码生成器。
 *
 * <p>根据数据库表反向生成 Entity、Mapper、Service、Controller 代码。
 * 使用前请修改数据库连接信息和表名。
 *
 * @author framework
 */
public class MybatisPlusGenerator {

    /** 数据库连接 URL */
    private static final String DB_URL = "jdbc:mysql://127.0.0.1:3306/framework_user"
            + "?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai";

    /** 数据库用户名 */
    private static final String DB_USERNAME = "root";

    /** 数据库密码 */
    private static final String DB_PASSWORD = "root";

    /** 作者名 */
    private static final String AUTHOR = "framework";

    /** 输出路径 */
    private static final String OUTPUT_DIR = System.getProperty("user.dir");

    /** 父包名 */
    private static final String PARENT_PACKAGE = "com.framework";

    /** 模块名 */
    private static final String MODULE_NAME = "user";

    /** 需要生成的表名 */
    private static final String[] TABLE_NAMES = {
            "sys_user", "sys_role", "sys_menu", "sys_user_role", "sys_role_menu"
    };

    /** 表前缀（生成类名时会自动去除） */
    private static final String TABLE_PREFIX = "sys_";

    public static void main(String[] args) {
        FastAutoGenerator.create(DB_URL, DB_USERNAME, DB_PASSWORD)
                .globalConfig(builder -> builder
                        .author(AUTHOR)
                        .outputDir(OUTPUT_DIR + "/src/main/java")
                        .commentDate("yyyy-MM-dd")
                        .disableOpenDir()
                )
                .packageConfig(builder -> builder
                        .parent(PARENT_PACKAGE)
                        .moduleName(MODULE_NAME)
                        .entity("entity")
                        .mapper("mapper")
                        .service("service")
                        .serviceImpl("service.impl")
                        .controller("controller")
                        .pathInfo(Collections.singletonMap(
                                OutputFile.xml, OUTPUT_DIR + "/src/main/resources/mapper"))
                )
                .strategyConfig(builder -> builder
                        .addInclude(TABLE_NAMES)
                        .addTablePrefix(TABLE_PREFIX)
                        .entityBuilder()
                        .enableLombok()
                        .enableTableFieldAnnotation()
                        .enableFileOverride()
                        .mapperBuilder()
                        .enableBaseResultMap()
                        .enableBaseColumnList()
                        .serviceBuilder()
                        .formatServiceFileName("%sService")
                        .controllerBuilder()
                        .enableRestStyle()
                )
                .templateEngine(new VelocityTemplateEngine())
                .execute();

        System.out.println("代码生成完成！输出路径: " + OUTPUT_DIR);
    }
}
