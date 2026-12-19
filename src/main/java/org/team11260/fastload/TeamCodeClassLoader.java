package org.team11260.fastload;

import dalvik.system.PathClassLoader;

import java.lang.annotation.Annotation;
import java.util.List;
import java.util.Set;

/**
 * Custom class loader to use the fast load dex bundle to get TeamCode classes
 * and prevent TeamCode classes from loading from the original APK.
 */
class TeamCodeClassLoader extends PathClassLoader {

    private static final List<String> IGNORED_ANNOTATIONS = List.of(
            "com.qualcomm.robotcore.hardware.configuration.annotations.I2cDeviceType"
    );

    private final Set<String> bundledClassNames;

    /**
     * @param bundledClassNames names of all the classes in the fast load dex bundle
     */
    public TeamCodeClassLoader(String urls, ClassLoader defaultClassLoader, Set<String> bundledClassNames) {
        super(urls, defaultClassLoader);
        this.bundledClassNames = bundledClassNames;
    }

    public Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        Class<?> loadedClass = findLoadedClass(name);
        if (null == loadedClass) {
            if (!bundledClassNames.contains(name)) {
                if (name.contains("org.firstinspires.ftc.teamcode")) {
                    // prevents classes that were deleted or renamed in fast load from being loaded from original APK
                    return RemovedTeamCodeClass.class;
                }
                // library classes must not reach shouldFastLoadClass, calling getEnclosingClass on some of them
                // (such as Ktor's PipelineCall) causes a native abort on Android 7.1 that cannot be caught
                return getParent().loadClass(name);
            }
            try {
                // check the APK class since calling findClass would permanently define the bundled class in this loader
                Class<?> defaultClass = getParent().loadClass(name);
                if (!shouldFastLoadClass(defaultClass)) {
                    return defaultClass;
                }
            } catch (ClassNotFoundException ignored) {
                // class is new in the fast load
            }
            loadedClass = findClass(name);
        }
        if (resolve) {
            resolveClass(loadedClass);
        }
        return loadedClass;
    }

    /**
     * Classes nested in an ignored class are also kept from the APK so their types match the APK class using them.
     * Only call this with classes that are in the fast load bundle, see {@link #loadClass(String, boolean)}.
     */
    static boolean shouldFastLoadClass(Class<?> loadedClass) {
        for (Class<?> checkedClass = loadedClass; checkedClass != null; checkedClass = checkedClass.getEnclosingClass()) {
            for (Annotation annotation : checkedClass.getAnnotations()) {
                for (String ignored : IGNORED_ANNOTATIONS) {
                    if (annotation.annotationType().getName().contains(ignored)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /**
     * Placeholder class for team code classes removed in a fast load
     */
    private static final class RemovedTeamCodeClass {
    }
}
